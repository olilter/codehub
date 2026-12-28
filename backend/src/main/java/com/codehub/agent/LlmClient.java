package com.codehub.agent;

import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * 模型客户端抽象：一次流式对话调用。
 * 实现方负责把增量文本通过 onDelta 回调推出（用于 SSE 直播），
 * 并返回完整的助手消息（文本 + 工具调用）与 token 用量。
 */
public interface LlmClient {

    record ToolCall(String id, String name, String arguments) {}

    /** role: system / user / assistant / tool */
    record Message(String role, String content, List<ToolCall> toolCalls,
                   String toolCallId, String name) {
        public static Message system(String content) { return new Message("system", content, null, null, null); }
        public static Message user(String content) { return new Message("user", content, null, null, null); }
        public static Message assistant(String content, List<ToolCall> toolCalls) {
            return new Message("assistant", content, toolCalls, null, null);
        }
        public static Message tool(String toolCallId, String name, String content) {
            return new Message("tool", content, null, toolCallId, name);
        }
    }

    /** parameters 为 JSON Schema（Map 形式） */
    record ToolSpec(String name, String description, Map<String, Object> parameters) {}

    record LlmResult(String content, List<ToolCall> toolCalls,
                     int promptTokens, int completionTokens) {}

    LlmResult chat(List<Message> messages, List<ToolSpec> tools, Consumer<String> onDelta);
}