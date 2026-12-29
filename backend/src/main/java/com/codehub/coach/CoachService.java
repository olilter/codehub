package com.codehub.coach;

import com.codehub.agent.AiProperties;
import com.codehub.agent.LlmClient;
import com.codehub.agent.LlmClient.Message;
import com.codehub.coach.CoachKnowledgeBase.Hit;
import com.codehub.common.BizException;
import com.codehub.entity.AgentTask;
import com.codehub.mapper.AgentTaskMapper;
import com.codehub.security.UserContext;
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
 * Git 教练对话：RAG 问答（检索知识库 → 注入 system prompt → 流式生成）。
 * 会话历史保存在服务端内存（按 用户+会话ID 隔离，闲置 2 小时回收），
 * 每次问答落 agent_task 审计（scene=COACH_CHAT，trace 含问题/命中知识块/回答）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CoachService {
    private final AiProperties props;
    private final LlmClient llmClient;
    private final CoachKnowledgeBase knowledgeBase;
    private final AgentTaskMapper taskMapper;
    private final ObjectMapper objectMapper;

    private static final int MAX_QUESTION_LEN = 1000;
    private static final int HISTORY_KEEP = 16;
    private static final long SESSION_IDLE_MS = 2 * 3600_000L;
    /** 单用户教练提问限流：12 次/分钟，防刷模型额度 */
    private static final int CHAT_MAX_PER_WINDOW = 12;
    private static final long CHAT_WINDOW_MS = 60_000L;

    private final Map<String, Session> sessions = new ConcurrentHashMap<>();
    private final Map<Long, ArrayDeque<Long>> chatHits = new ConcurrentHashMap<>();
    private final ExecutorService executor = Executors.newFixedThreadPool(3, r -> {
        Thread t = new Thread(r, "coach-chat");
        t.setDaemon(true);
        return t;
    });
    private final java.util.concurrent.ScheduledExecutorService janitor =
            Executors.newSingleThreadScheduledExecutor(r -> {
                Thread t = new Thread(r, "coach-janitor");
                t.setDaemon(true);
                return t;
            });

    private static class Session {
        final List<Message> history = new ArrayList<>();
        volatile long lastAccess = System.currentTimeMillis();
        volatile boolean running;
        volatile boolean cancelled;
        /** 代际令牌：stop 立即释放 running 后，旧生成线程不得再影响新会话状态 */
        volatile long generation;
    }

    private static final String PERSONA = """
            你是 CodeHub 代码托管平台的「Git 教练」，面向高校学生、Git 新手。用中文、大白话和类比讲清概念，像教练一样解释"为什么"，不只是丢命令。
            回答要求：
            1. 优先依据下方「参考知识」回答；参考知识与问题无关时，可凭 Git 通识回答，但不要编造 CodeHub 平台不存在的功能。
            2. 简洁：一般 300 字以内，用「- 」或数字分点；正文用纯文本，不要用 **加粗**、# 标题等 Markdown 标记；命令放在 ``` 代码块里。
            3. 涉及危险操作（force push、reset --hard、丢弃未提交修改等）必须提醒后果。
            4. 只回答 Git、CodeHub 平台使用、代码协作相关的问题，其他话题礼貌说明你只负责 Git 教学。
            5. 不确定就直说不确定，不要编造。
            """;

    @jakarta.annotation.PostConstruct
    public void startJanitor() {
        janitor.scheduleWithFixedDelay(() -> {
            long now = System.currentTimeMillis();
            sessions.entrySet().removeIf(e -> now - e.getValue().lastAccess > SESSION_IDLE_MS);
            chatHits.entrySet().removeIf(e -> {
                synchronized (e.getValue()) {
                    while (!e.getValue().isEmpty() && now - e.getValue().peekFirst() > CHAT_WINDOW_MS) {
                        e.getValue().pollFirst();
                    }
                    return e.getValue().isEmpty();
                }
            });
        }, 30, 30, java.util.concurrent.TimeUnit.MINUTES);
    }

    @PreDestroy
    public void shutdown() {
        janitor.shutdownNow();
        executor.shutdownNow();
    }

    /** 请求线程：鉴权由拦截器完成，这里做校验、检索与去重，生成循环交给独立线程 */
    public SseEmitter chat(String sessionId, String question) {
        if (!props.isEnabled()) {
            throw new BizException(400, "AI 功能未启用");
        }
        if (question == null || question.isBlank()) {
            throw new BizException(400, "问题不能为空");
        }
        question = question.trim();
        if (question.length() > MAX_QUESTION_LEN) {
            throw new BizException(400, "问题过长（最多 " + MAX_QUESTION_LEN + " 字）");
        }
        if (sessionId == null || sessionId.isBlank() || sessionId.length() > 64) {
            throw new BizException(400, "会话ID无效");
        }
        long now = System.currentTimeMillis();
        // 单用户提问限流
        Long uid = UserContext.userId();
        ArrayDeque<Long> rate = chatHits.computeIfAbsent(uid, k -> new ArrayDeque<>());
        synchronized (rate) {
            while (!rate.isEmpty() && now - rate.peekFirst() > CHAT_WINDOW_MS) rate.pollFirst();
            if (rate.size() >= CHAT_MAX_PER_WINDOW) {
                throw new BizException(429, "提问过于频繁，请稍后再试");
            }
            rate.addLast(now);
        }
        String key = uid + ":" + sessionId;
        sessions.entrySet().removeIf(e -> now - e.getValue().lastAccess > SESSION_IDLE_MS);
        Session session = sessions.computeIfAbsent(key, k -> new Session());
        final long myGen;
        synchronized (session) {
            if (session.running) {
                throw new BizException(409, "上一条回答还在生成中，请稍候");
            }
            session.running = true;
            session.cancelled = false;
            myGen = ++session.generation;
        }
        List<Hit> hits;
        AgentTask task = new AgentTask();
        task.setTriggerUserId(UserContext.userId());
        task.setScene("COACH_CHAT");
        task.setModel("mock".equals(props.getProvider()) ? "mock" : props.getModel());
        task.setStatus("RUNNING");
        task.setSteps(1);
        task.setPromptTokens(0);
        task.setCompletionTokens(0);
        try {
            hits = knowledgeBase.search(question, 3);
            taskMapper.insert(task);
        } catch (Exception e) {
            // 生成线程尚未接管，这里必须释放 running，否则该会话卡死
            session.running = false;
            throw e;
        }

        List<Message> history;
        synchronized (session) {
            history = new ArrayList<>(session.history);
        }
        SseEmitter emitter = new SseEmitter(180_000L);
        final String q = question;
        executor.submit(() -> run(session, task, emitter, history, q, hits, myGen));
        return emitter;
    }

    /** 停止生成：立即释放会话占用；旧生成线程凭代际令牌自行退场，不影响新提问 */
    public void stop(String sessionId) {
        if (sessionId == null || sessionId.isBlank()) {
            return;
        }
        Session session = sessions.get(UserContext.userId() + ":" + sessionId);
        if (session != null) {
            session.cancelled = true;
            synchronized (session) {
                session.running = false;
            }
        }
    }

    private void run(Session session, AgentTask task, SseEmitter emitter,
                     List<Message> history, String question, List<Hit> hits, long myGen) {
        try {
            List<Map<String, Object>> refs = new ArrayList<>();
            StringBuilder kb = new StringBuilder();
            for (Hit h : hits) {
                refs.add(Map.of("id", h.chunk().id(), "title", h.chunk().title(),
                        "score", Math.round(h.score() * 100) / 100.0, "content", h.chunk().content()));
                kb.append("【").append(h.chunk().title()).append("】\n").append(h.chunk().content()).append("\n\n");
            }
            String system = PERSONA + (hits.isEmpty()
                    ? "\n（本次未检索到相关知识块，请凭 Git 通识谨慎回答。）"
                    : "\n参考知识（检索自平台知识库，可能不完全相关）：\n" + kb);
            send(emitter, "refs", refs);

            List<Message> messages = new ArrayList<>();
            messages.add(Message.system(system));
            messages.addAll(history);
            messages.add(Message.user(question));
            LlmClient.LlmResult r = llmClient.chat(messages, null, d -> {
                if (session.cancelled || session.generation != myGen) {
                    throw new java.util.concurrent.CancellationException("用户停止生成");
                }
                send(emitter, "delta", Map.of("text", d));
            });
            if (session.cancelled || session.generation != myGen) {
                throw new java.util.concurrent.CancellationException("用户停止生成");
            }
            if (r.content() == null || r.content().isBlank()) {
                throw new BizException(502, "模型未返回有效回答");
            }
            synchronized (session) {
                if (session.generation == myGen && !session.cancelled) {
                    session.history.add(Message.user(question));
                    session.history.add(Message.assistant(r.content(), null));
                    while (session.history.size() > HISTORY_KEEP) {
                        session.history.remove(0);
                    }
                }
            }
            task.setStatus("DONE");
            task.setPromptTokens(r.promptTokens());
            task.setCompletionTokens(r.completionTokens());
            task.setTrace(objectMapper.writeValueAsString(Map.of(
                    "question", question,
                    "refs", refs.stream().map(m -> Map.of("id", m.get("id"), "title", m.get("title"), "score", m.get("score"))).toList(),
                    "answer", r.content())));
            send(emitter, "done", Map.of("taskId", task.getId()));
        } catch (Exception e) {
            if (session.cancelled || session.generation != myGen) {
                task.setStatus("CANCELLED");
                task.setError("用户停止生成");
                send(emitter, "error", Map.of("message", "已停止生成"));
            } else {
                log.warn("教练对话失败 task={}", task.getId(), e);
                task.setStatus("FAILED");
                String msg = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
                task.setError(msg.length() > 900 ? msg.substring(0, 900) : msg);
                send(emitter, "error", Map.of("message", msg));
            }
        } finally {
            synchronized (session) {
                if (session.generation == myGen) {
                    session.running = false;
                }
            }
            session.lastAccess = System.currentTimeMillis();
            task.setFinishedAt(LocalDateTime.now());
            taskMapper.updateById(task);
            try {
                emitter.complete();
            } catch (Exception ignore) {
                // 客户端已断开
            }
        }
    }

    private void send(SseEmitter emitter, String event, Object data) {
        try {
            emitter.send(SseEmitter.event().name(event)
                    .data(objectMapper.writeValueAsString(data), MediaType.TEXT_PLAIN));
        } catch (Exception e) {
            // 客户端断开不中断：回答仍会写入会话历史与审计
        }
    }
}