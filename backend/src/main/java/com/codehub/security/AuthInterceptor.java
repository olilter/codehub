package com.codehub.security;

import com.codehub.common.BizException;
import io.jsonwebtoken.Claims;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.AsyncHandlerInterceptor;

/**
 * 接口层统一登录鉴权：解析 Bearer Token，未登录返回401。
 * 匿名可访问接口（公开仓库浏览等）由 @Anonymous 标注，登录态可选解析。
 */
@Component
@RequiredArgsConstructor
public class AuthInterceptor implements AsyncHandlerInterceptor {
    private final JwtUtil jwtUtil;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        // 线程复用兜底：SSE 等异步请求释放线程时不走 afterCompletion，可能残留上一请求的身份
        UserContext.clear();
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        String header = request.getHeader("Authorization");
        boolean anonymous = handler instanceof org.springframework.web.method.HandlerMethod hm
                && (hm.hasMethodAnnotation(Anonymous.class)
                    || hm.getBeanType().isAnnotationPresent(Anonymous.class));
        if (header != null && header.startsWith("Bearer ")) {
            try {
                Claims claims = jwtUtil.parse(header.substring(7));
                UserContext.set(new UserContext.LoginUser(
                        Long.valueOf(claims.getSubject()), claims.get("username", String.class)));
                return true;
            } catch (Exception e) {
                if (!anonymous) {
                    throw new BizException(401, "登录已过期，请重新登录");
                }
            }
        }
        if (anonymous) {
            return true;
        }
        throw new BizException(401, "请先登录");
    }

    @Override
    public void afterConcurrentHandlingStarted(HttpServletRequest request, HttpServletResponse response, Object handler) {
        UserContext.clear();
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        UserContext.clear();
    }
}