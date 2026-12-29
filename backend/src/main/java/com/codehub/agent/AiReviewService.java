package com.codehub.agent;

import com.codehub.agent.LlmClient.Message;
import com.codehub.agent.LlmClient.LlmResult;
import com.codehub.agent.LlmClient.ToolCall;
import com.codehub.agent.LlmClient.ToolSpec;
import com.codehub.common.BizException;
import com.codehub.entity.AgentTask;
import com.codehub.entity.PrComment;
import com.codehub.entity.PullRequest;
import com.codehub.entity.Repo;
import com.codehub.mapper.AgentTaskMapper;
import com.codehub.security.PermissionService;
import com.codehub.security.RepoRole;
import com.codehub.service.PrService;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * PR 评审 Agent：手写 ReAct 循环（模型思考 → 调工具 → 观察结果 → 再思考），
 * 过程通过 SSE 直播，最终意见以 codehub-ai 身份写入 PR 评论，全程落 agent_task 审计。
 * AI 不参与状态机流转，最终审核权在人。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AiReviewService {
    private final AiProperties props;
    private final LlmClient llmClient;
    private final ToolRegistry toolRegistry;
    private final AgentTaskMapper taskMapper;
    private final PrService prService;
    private final PermissionService permissionService;
    private final AgentBootstrap bootstrap;
    private final ObjectMapper objectMapper;

    /** 同一 PR 同时只允许一个评审任务 */
    private final Set<Long> running = ConcurrentHashMap.newKeySet();
    /** 单用户发起 AI 评审限流：6 次/分钟 */
    private static final int USER_MAX_PER_WINDOW = 6;
    private static final long USER_WINDOW_MS = 60_000L;
    private final Map<Long, ArrayDeque<Long>> userHits = new ConcurrentHashMap<>();
    private final ExecutorService executor = Executors.newFixedThreadPool(2, r -> {
        Thread t = new Thread(r, "ai-review");
        t.setDaemon(true);
        return t;
    });

    private static final String SYSTEM_PROMPT = """
            你是 CodeHub 代码评审平台的"AI 助教"，为 Pull Request 提供初审意见。平台用户是高校学生、Git 新手。
            工作方式：
            1. 先调用 get_pr_diff 查看变更；上下文不足时用 read_file 读完整文件、list_commits 看提交历史、merge_preview 预检冲突。
            2. 信息足够后直接输出最终意见，不要再调用工具。
            输出要求（中文、简洁，总长 500 字以内）：
            - 总体评价：一两句话概括本次变更。
            - 风险点：列出具体问题并引用文件与行号；没有明显问题就直说，不要编造。
            - 建议：可执行的改进建议，像教练一样解释"为什么"。
            红线：你只给初审意见，不做通过/拒绝/合并决定，最终审核权在人。不输出与本次变更无关的内容。""";

    @PreDestroy
    public void shutdown() {
        executor.shutdownNow();
    }

    /** 请求线程：完成鉴权与去重，随后把循环交给独立线程（UserContext 是 ThreadLocal，不跨线程） */
    public SseEmitter start(Long prId) {
        if (!props.isEnabled()) {
            throw new BizException(400, "AI 评审功能未启用");
        }
        PullRequest pr = prService.getPrOrThrow(prId);
        Repo repo = permissionService.check(pr.getRepoId(), RepoRole.DEVELOPER);
        if (!"OPEN".equals(pr.getStatus()) && !"REVIEWING".equals(pr.getStatus())) {
            throw new BizException(400, "PR已结束（" + pr.getStatus() + "），不可进行AI评审");
        }
        Long uid = com.codehub.security.UserContext.userId();
        long now = System.currentTimeMillis();
        ArrayDeque<Long> hits = userHits.computeIfAbsent(uid, k -> new ArrayDeque<>());
        synchronized (hits) {
            while (!hits.isEmpty() && now - hits.peekFirst() > USER_WINDOW_MS) hits.pollFirst();
            if (hits.size() >= USER_MAX_PER_WINDOW) {
                throw new BizException(429, "AI评审发起过于频繁，请稍后再试");
            }
            hits.addLast(now);
        }
        if (!running.add(prId)) {
            throw new BizException(409, "该PR的AI评审正在进行中");
        }
        try {
            AgentTask task = new AgentTask();
            task.setRepoId(pr.getRepoId());
            task.setPrId(prId);
            task.setTriggerUserId(com.codehub.security.UserContext.userId());
            task.setScene("PR_REVIEW");
            task.setModel("mock".equals(props.getProvider()) ? "mock" : props.getModel());
            task.setStatus("RUNNING");
            task.setSteps(0);
            task.setPromptTokens(0);
            task.setCompletionTokens(0);
            taskMapper.insert(task);

            SseEmitter emitter = new SseEmitter(300_000L);
            ToolRegistry.ToolContext ctx = new ToolRegistry.ToolContext(repo, pr);
            executor.submit(() -> run(task, ctx, emitter));
            return emitter;
        } catch (Exception e) {
            // 落库/提交失败时异步任务的 finally 不会执行，必须在此释放去重标记，否则该PR永久409
            running.remove(prId);
            throw e;
        }
    }

    private void run(AgentTask task, ToolRegistry.ToolContext ctx, SseEmitter emitter) {
        List<Map<String, Object>> trace = new ArrayList<>();
        int steps = 0;
        int promptTokens = 0;
        int completionTokens = 0;
        try {
            List<Message> messages = new ArrayList<>();
            messages.add(Message.system(SYSTEM_PROMPT));
            messages.add(Message.user(prContext(ctx.pr())));
            List<ToolSpec> tools = toolRegistry.specs();
            String finalText = null;

            while (steps < props.getMaxSteps()) {
                steps++;
                send(emitter, "step", Map.of("step", steps));
                LlmResult r = llmClient.chat(messages, tools,
                        d -> send(emitter, "delta", Map.of("text", d)));
                promptTokens += r.promptTokens();
                completionTokens += r.completionTokens();
                Map<String, Object> tr = new LinkedHashMap<>();
                tr.put("step", steps);
                tr.put("content", r.content());
                if (r.toolCalls() != null && !r.toolCalls().isEmpty()) {
                    messages.add(Message.assistant(r.content(), r.toolCalls()));
                    List<Map<String, Object>> callTraces = new ArrayList<>();
                    for (ToolCall call : r.toolCalls()) {
                        send(emitter, "tool_call", Map.of("name", call.name(), "arguments", call.arguments()));
                        String result = toolRegistry.execute(ctx, call.name(), call.arguments());
                        send(emitter, "tool_result", Map.of("name", call.name(), "result", abbreviate(result, 1500)));
                        messages.add(Message.tool(call.id(), call.name(), result));
                        callTraces.add(Map.of("name", call.name(), "arguments", call.arguments(), "result", result));
                    }
                    tr.put("toolCalls", callTraces);
                    trace.add(tr);
                } else {
                    trace.add(tr);
                    finalText = r.content();
                    break;
                }
            }
            if (finalText == null || finalText.isBlank()) {
                // 步数耗尽仍未收敛：撤掉工具强制输出结论
                steps++;
                send(emitter, "step", Map.of("step", steps));
                messages.add(Message.user("已达到工具调用步数上限，请基于以上信息直接输出最终评审意见，不要再调用工具。"));
                LlmResult r = llmClient.chat(messages, List.of(),
                        d -> send(emitter, "delta", Map.of("text", d)));
                promptTokens += r.promptTokens();
                completionTokens += r.completionTokens();
                finalText = r.content();
                trace.add(Map.of("step", steps, "content", finalText, "forced", true));
            }
            if (finalText == null || finalText.isBlank()) {
                throw new BizException(502, "模型未返回有效评审意见");
            }
            PrComment comment = prService.aiComment(ctx.pr().getId(), bootstrap.getAiUserId(), finalText);
            task.setStatus("DONE");
            task.setResultCommentId(comment.getId());
            send(emitter, "done", Map.of("commentId", comment.getId(), "taskId", task.getId()));
        } catch (Exception e) {
            log.warn("AI评审失败 prId={}", ctx.pr().getId(), e);
            task.setStatus("FAILED");
            task.setError(abbreviate(e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage(), 900));
            send(emitter, "error", Map.of("message", e.getMessage() == null ? "未知错误" : e.getMessage()));
        } finally {
            task.setSteps(steps);
            task.setPromptTokens(promptTokens);
            task.setCompletionTokens(completionTokens);
            task.setFinishedAt(LocalDateTime.now());
            try {
                task.setTrace(objectMapper.writeValueAsString(trace));
            } catch (Exception ignore) {
                // 轨迹序列化失败不影响主流程
            }
            taskMapper.updateById(task);
            running.remove(ctx.pr().getId());
            try {
                emitter.complete();
            } catch (Exception ignore) {
                // 客户端已断开
            }
        }
    }

    private String prContext(PullRequest pr) {
        return "请评审以下PR：\n标题：" + pr.getTitle()
                + "\n分支：" + pr.getSourceBranch() + " → " + pr.getTargetBranch()
                + "\n描述：" + (pr.getDescription() == null || pr.getDescription().isBlank() ? "（无）" : pr.getDescription());
    }

    private void send(SseEmitter emitter, String event, Object data) {
        try {
            emitter.send(SseEmitter.event().name(event)
                    .data(objectMapper.writeValueAsString(data), MediaType.TEXT_PLAIN));
        } catch (Exception e) {
            // 客户端断开不中断任务：评审意见仍会落库
        }
    }

    private static String abbreviate(String s, int max) {
        return s.length() > max ? s.substring(0, max) + "…" : s;
    }
}