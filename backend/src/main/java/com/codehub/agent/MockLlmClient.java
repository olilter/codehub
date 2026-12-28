package com.codehub.agent;

import com.codehub.common.BizException;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.function.Consumer;

/**
 * 联调用 Mock：无需密钥即可跑通完整链路。
 * 评审模式（tools 非空）：第一步固定调用 get_pr_diff，拿到结果后流式输出初审意见。
 * 教练模式（tools 为 null）：直接流式输出一段教练回复。
 */
@Component
@ConditionalOnProperty(prefix = "codehub.ai", name = "provider", havingValue = "mock", matchIfMissing = true)
public class MockLlmClient implements LlmClient {

    private static final String FINAL_TEXT = """
            【AI 初审意见】（Mock 演示数据，切换真实模型后为实际分析）

            总体评价：本次变更已完成工具调用链路验证，diff 获取正常。

            风险点：
            1. 请人工确认变更是否包含敏感信息（密钥、密码、内网地址）。
            2. 请检查新增逻辑是否有对应的测试或手动验证记录。

            建议：
            - 提交说明写清楚"为什么改"，而不只是"改了什么"。
            - 若涉及多文件改动，建议拆分为更小的 PR，便于评审。

            以上为 AI 初步意见，仅供参考，最终审核结论由人工评审给出。""";

    private static final String COACH_TEXT = """
            【教练 Mock 回复】当前未接入真实模型，这段文字用于验证对话与检索链路。

            配置 codehub.ai.provider=openai 并填入密钥后，这里会基于知识库检索结果给出针对性讲解。

            你可以先试试这些问题：
            - commit 和 push 有什么区别？
            - 遇到冲突怎么解决？
            - 为什么不能 force push？""";

    @Override
    public LlmResult chat(List<Message> messages, List<ToolSpec> tools, Consumer<String> onDelta) {
        if (tools == null) {
            stream(COACH_TEXT, onDelta);
            return new LlmResult(COACH_TEXT, List.of(), 300, 120);
        }
        boolean hasToolResult = messages.stream().anyMatch(m -> "tool".equals(m.role()));
        if (!hasToolResult && !tools.isEmpty()) {
            return new LlmResult("", List.of(new ToolCall("mock_call_1", "get_pr_diff", "{}")), 100, 10);
        }
        stream(FINAL_TEXT, onDelta);
        return new LlmResult(FINAL_TEXT, List.of(), 800, 200);
    }

    /** 按小段推送，模拟真实流式输出 */
    private void stream(String text, Consumer<String> onDelta) {
        for (int i = 0; i < text.length(); i += 12) {
            onDelta.accept(text.substring(i, Math.min(i + 12, text.length())));
            try {
                Thread.sleep(30);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new BizException(500, "AI 生成被中断");
            }
        }
    }
}