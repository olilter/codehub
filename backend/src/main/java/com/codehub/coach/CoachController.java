package com.codehub.coach;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/** Git 教练对话入口（登录后可用，鉴权由 AuthInterceptor 统一完成） */
@RestController
@RequiredArgsConstructor
public class CoachController {
    private final CoachService coachService;

    public record ChatRequest(String sessionId, String message) {}

    // 勿加 produces=text/event-stream：会约束异常响应的内容协商，把 400/401/409 变成 200 空体
    @PostMapping("/api/coach/chat")
    public SseEmitter chat(@RequestBody ChatRequest req) {
        return coachService.chat(req.sessionId(), req.message());
    }
}