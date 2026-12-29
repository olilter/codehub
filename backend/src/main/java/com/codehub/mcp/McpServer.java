package com.codehub.mcp;

import com.codehub.common.BizException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 手写 MCP 协议层（JSON-RPC 2.0，Streamable HTTP 传输的 JSON 响应模式）。
 * 支持 initialize / ping / tools/list / tools/call 与通知消息；
 * 会话是无状态的：initialize 时发放 Mcp-Session-Id，后续请求不强制校验，
 * 因为每个请求都自带平台 Bearer Token，鉴权与权限完全由平台侧完成。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class McpServer {
    private final McpTools tools;
    private final ObjectMapper objectMapper;

    public static final String PROTOCOL_VERSION = "2025-03-26";

    /** 处理单条或批量请求；返回 null 表示全部是通知，HTTP 层应答 202 */
    public JsonNode handle(JsonNode request) {
        if (request.isArray()) {
            ArrayNode responses = objectMapper.createArrayNode();
            for (JsonNode item : request) {
                JsonNode resp = handleOne(item);
                if (resp != null) responses.add(resp);
            }
            return responses.isEmpty() ? null : responses;
        }
        return handleOne(request);
    }

    private JsonNode handleOne(JsonNode req) {
        if (!req.isObject() || !"2.0".equals(req.path("jsonrpc").asText()) || !req.path("method").isTextual()) {
            return error(req.path("id"), -32600, "Invalid Request");
        }
        String method = req.get("method").asText();
        JsonNode id = req.get("id");
        boolean notification = id == null || id.isNull();
        JsonNode params = req.path("params");
        try {
            JsonNode result = switch (method) {
                case "initialize" -> initialize();
                case "ping" -> objectMapper.createObjectNode();
                case "tools/list" -> toolsList();
                case "tools/call" -> toolsCall(params);
                default -> null;
            };
            if (notification) return null; // notifications/initialized 等一律吞掉
            if (result == null) return error(id, -32601, "Method not found: " + method);
            return success(id, result);
        } catch (InvalidParams e) {
            return notification ? null : error(id, -32602, e.getMessage());
        } catch (Exception e) {
            log.error("MCP 处理异常: method={}", method, e);
            // 内部异常细节只进日志，不随协议回传
            return notification ? null : error(id, -32603, "Internal error，请查看服务端日志");
        }
    }

    private ObjectNode initialize() {
        ObjectNode result = objectMapper.createObjectNode();
        result.put("protocolVersion", PROTOCOL_VERSION);
        result.set("capabilities", objectMapper.createObjectNode().set("tools", objectMapper.createObjectNode()));
        ObjectNode info = result.putObject("serverInfo");
        info.put("name", "codehub-mcp");
        info.put("version", "1.0.0");
        result.put("instructions",
                "CodeHub 私有代码托管与评审平台。所有工具只读；先用 list_repos 拿 repoId，"
                        + "PR 用仓库内编号 number（如 #8）。写操作（评论/审核/合并）请在平台网页内完成。");
        return result;
    }

    private ObjectNode toolsList() {
        ObjectNode result = objectMapper.createObjectNode();
        ArrayNode arr = result.putArray("tools");
        for (McpTools.Tool t : tools.list()) {
            ObjectNode tool = arr.addObject();
            tool.put("name", t.name());
            tool.put("description", t.description());
            tool.set("inputSchema", objectMapper.valueToTree(t.inputSchema()));
        }
        return result;
    }

    private ObjectNode toolsCall(JsonNode params) {
        String name = params.path("name").asText("");
        if (name.isBlank() || !tools.has(name)) {
            throw new InvalidParams("未知工具: " + name);
        }
        JsonNode args = params.path("arguments");
        ObjectNode result = objectMapper.createObjectNode();
        ArrayNode content = result.putArray("content");
        try {
            String text = tools.execute(name, args);
            content.addObject().put("type", "text").put("text", text);
            result.put("isError", false);
        } catch (BizException e) {
            // MCP 约定：工具执行失败放在 result.isError 里反馈给模型，而非协议级 error
            content.addObject().put("type", "text").put("text", "工具执行失败[" + e.getCode() + "]: " + e.getMessage());
            result.put("isError", true);
        } catch (Exception e) {
            log.warn("MCP 工具执行异常: {}", name, e);
            content.addObject().put("type", "text").put("text", "工具执行失败: 服务端异常，请检查配置或稍后重试");
            result.put("isError", true);
        }
        return result;
    }

    private ObjectNode success(JsonNode id, JsonNode result) {
        ObjectNode resp = objectMapper.createObjectNode();
        resp.put("jsonrpc", "2.0");
        resp.set("id", id);
        resp.set("result", result);
        return resp;
    }

    private ObjectNode error(JsonNode id, int code, String message) {
        ObjectNode resp = objectMapper.createObjectNode();
        resp.put("jsonrpc", "2.0");
        resp.set("id", id == null || id.isMissingNode() ? objectMapper.nullNode() : id);
        ObjectNode err = resp.putObject("error");
        err.put("code", code);
        err.put("message", message);
        return resp;
    }

    private static class InvalidParams extends RuntimeException {
        InvalidParams(String message) { super(message); }
    }
}