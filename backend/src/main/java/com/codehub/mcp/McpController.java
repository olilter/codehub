package com.codehub.mcp;

import com.codehub.security.Anonymous;
import com.codehub.security.UserContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/**
 * MCP Streamable HTTP 端点：单端点 POST /api/mcp，请求/响应均为 JSON-RPC 2.0。
 * 标注 @Anonymous 是为了自己掌控 401 的 HTTP 语义（MCP 客户端依赖真实状态码），
 * 有效 Bearer 仍由 AuthInterceptor 解析进 UserContext，这里只检查是否已登录。
 * 不支持 GET 服务端推流（本平台工具全部是同步请求-响应，无需服务器主动推送）。
 */
@Anonymous
@RestController
@RequestMapping("/api/mcp")
@RequiredArgsConstructor
public class McpController {
    private final McpServer server;
    private final ObjectMapper objectMapper;

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<String> post(@RequestBody String body) {
        if (UserContext.userId() == null) {
            return ResponseEntity.status(401)
                    .header("WWW-Authenticate", "Bearer")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body("{\"jsonrpc\":\"2.0\",\"id\":null,\"error\":{\"code\":-32001,"
                            + "\"message\":\"未认证：请携带 CodeHub 平台的 Bearer Token\"}}");
        }
        JsonNode request;
        try {
            request = objectMapper.readTree(body);
        } catch (Exception e) {
            return json(200, "{\"jsonrpc\":\"2.0\",\"id\":null,\"error\":{\"code\":-32700,\"message\":\"Parse error\"}}");
        }
        JsonNode response = server.handle(request);
        if (response == null) {
            return ResponseEntity.accepted().build(); // 纯通知
        }
        ResponseEntity.BodyBuilder builder = ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON);
        if (request.isObject() && "initialize".equals(request.path("method").asText())) {
            builder.header("Mcp-Session-Id", UUID.randomUUID().toString());
        }
        return builder.body(response.toString());
    }

    @GetMapping
    public ResponseEntity<Void> get() {
        if (UserContext.userId() == null) return unauthorized();
        return ResponseEntity.status(405).header("Allow", "POST, DELETE").build();
    }

    @DeleteMapping
    public ResponseEntity<Void> delete() {
        if (UserContext.userId() == null) return unauthorized();
        return ResponseEntity.ok().build(); // 无状态会话，终止即空操作
    }

    private ResponseEntity<Void> unauthorized() {
        return ResponseEntity.status(401).header("WWW-Authenticate", "Bearer").build();
    }

    private ResponseEntity<String> json(int status, String body) {
        return ResponseEntity.status(status).contentType(MediaType.APPLICATION_JSON).body(body);
    }
}