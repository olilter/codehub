package com.codehub.agent;

import com.codehub.common.BizException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * OpenAI 兼容 /chat/completions 流式客户端（JDK HttpClient，零额外依赖）。
 * 兼容阿里 Token Plan、Ollama 等 OpenAI 格式端点；解析 SSE 增量，
 * 累积 content 与 tool_calls 分片，透传文本增量给上层做直播。
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "codehub.ai", name = "provider", havingValue = "openai")
public class OpenAiLlmClient implements LlmClient {
    private final AiProperties props;
    private final ObjectMapper objectMapper;

    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(15)).build();

    /** 启动即提示配置缺口，避免拖到第一次调用才暴露 */
    @jakarta.annotation.PostConstruct
    public void validateConfig() {
        if (props.isEnabled() && (isBlank(props.getApiKey()) || isBlank(props.getBaseUrl()) || isBlank(props.getModel()))) {
            log.warn("provider=openai 但 api-key/base-url/model 未配置完整，AI 调用将失败；请设置 CODEHUB_AI_KEY 或改用 provider: mock 联调");
        }
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    @Override
    public LlmResult chat(List<Message> messages, List<ToolSpec> tools, Consumer<String> onDelta) {
        if (props.getApiKey() == null || props.getApiKey().isBlank()
                || props.getModel() == null || props.getModel().isBlank()) {
            throw new BizException(500, "AI 配置缺失：请先设置 codehub.ai.api-key 与 codehub.ai.model");
        }
        if (props.getBaseUrl() == null || props.getBaseUrl().isBlank()) {
            throw new BizException(500, "AI 配置缺失：请先设置 codehub.ai.base-url");
        }
        String url = props.getBaseUrl().replaceAll("/+$", "") + "/chat/completions";
        String body = buildBody(messages, tools);
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(props.getTimeoutSeconds()))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + props.getApiKey())
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                .build();
        try {
            HttpResponse<java.util.stream.Stream<String>> response =
                    http.send(request, HttpResponse.BodyHandlers.ofLines());
            if (response.statusCode() != 200) {
                String err = response.body().limit(20).collect(Collectors.joining("\n"));
                throw new BizException(502, "模型服务调用失败 HTTP " + response.statusCode() + ": "
                        + (err.length() > 300 ? err.substring(0, 300) : err));
            }
            return parseStream(response.body(), onDelta);
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            throw new BizException(502, "模型服务连接失败: " + e.getMessage());
        }
    }

    private String buildBody(List<Message> messages, List<ToolSpec> tools) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", props.getModel());
        body.put("stream", true);
        body.put("stream_options", Map.of("include_usage", true));
        List<Map<String, Object>> ms = new ArrayList<>();
        for (Message m : messages) {
            Map<String, Object> mm = new LinkedHashMap<>();
            mm.put("role", m.role());
            mm.put("content", m.content() == null ? "" : m.content());
            if ("assistant".equals(m.role()) && m.toolCalls() != null && !m.toolCalls().isEmpty()) {
                List<Map<String, Object>> tcs = new ArrayList<>();
                for (ToolCall tc : m.toolCalls()) {
                    tcs.add(Map.of("id", tc.id(), "type", "function",
                            "function", Map.of("name", tc.name(), "arguments", tc.arguments())));
                }
                mm.put("tool_calls", tcs);
            }
            if ("tool".equals(m.role())) {
                mm.put("tool_call_id", m.toolCallId());
            }
            ms.add(mm);
        }
        body.put("messages", ms);
        if (tools != null && !tools.isEmpty()) {
            List<Map<String, Object>> ts = new ArrayList<>();
            for (ToolSpec t : tools) {
                ts.add(Map.of("type", "function", "function",
                        Map.of("name", t.name(), "description", t.description(), "parameters", t.parameters())));
            }
            body.put("tools", ts);
        }
        try {
            return objectMapper.writeValueAsString(body);
        } catch (Exception e) {
            throw new BizException(500, "构造模型请求失败: " + e.getMessage());
        }
    }

    /** 逐行解析 SSE：累积正文增量与 tool_calls 分片（按 index 归并） */
    private LlmResult parseStream(java.util.stream.Stream<String> lines, Consumer<String> onDelta) {
        StringBuilder content = new StringBuilder();
        TreeMap<Integer, ToolCallAcc> calls = new TreeMap<>();
        int[] usage = new int[2];
        lines.forEach(line -> {
            if (!line.startsWith("data:")) return;
            String data = line.substring(5).trim();
            if (data.isEmpty() || "[DONE]".equals(data)) return;
            JsonNode chunk;
            try {
                chunk = objectMapper.readTree(data);
            } catch (Exception e) {
                log.warn("无法解析模型流式分片: {}", data);
                return;
            }
            JsonNode u = chunk.path("usage");
            if (u.isObject()) {
                usage[0] = u.path("prompt_tokens").asInt(usage[0]);
                usage[1] = u.path("completion_tokens").asInt(usage[1]);
            }
            JsonNode choices = chunk.path("choices");
            if (!choices.isArray() || choices.isEmpty()) return;
            JsonNode delta = choices.get(0).path("delta");
            JsonNode c = delta.path("content");
            if (c.isTextual() && !c.asText().isEmpty()) {
                content.append(c.asText());
                onDelta.accept(c.asText());
            }
            for (JsonNode tc : delta.path("tool_calls")) {
                int idx = tc.path("index").asInt(0);
                ToolCallAcc acc = calls.computeIfAbsent(idx, k -> new ToolCallAcc());
                if (tc.hasNonNull("id")) acc.id = tc.get("id").asText();
                JsonNode fn = tc.path("function");
                if (fn.hasNonNull("name")) acc.name = fn.get("name").asText();
                if (fn.hasNonNull("arguments")) acc.args.append(fn.get("arguments").asText());
            }
        });
        List<ToolCall> toolCalls = new ArrayList<>();
        for (ToolCallAcc acc : calls.values()) {
            toolCalls.add(new ToolCall(acc.id == null ? "call_" + toolCalls.size() : acc.id,
                    acc.name == null ? "" : acc.name, acc.args.toString()));
        }
        return new LlmResult(content.toString(), toolCalls, usage[0], usage[1]);
    }

    private static class ToolCallAcc {
        String id;
        String name;
        StringBuilder args = new StringBuilder();
    }
}