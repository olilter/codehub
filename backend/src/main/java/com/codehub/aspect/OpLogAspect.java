package com.codehub.aspect;

import com.codehub.entity.OperationLog;
import com.codehub.mapper.OperationLogMapper;
import com.codehub.security.UserContext;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.AfterReturning;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.Arrays;

/** AOP操作日志切面：关键行为成功后异步落库，失败不影响业务 */
@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class OpLogAspect {
    private final OperationLogMapper logMapper;

    @AfterReturning("@annotation(opLog)")
    public void record(JoinPoint jp, OpLog opLog) {
        try {
            OperationLog entry = new OperationLog();
            entry.setUserId(UserContext.userId());
            entry.setUsername(UserContext.username());
            entry.setAction(opLog.action());
            if (!opLog.repoIdParam().isEmpty()) {
                MethodSignature sig = (MethodSignature) jp.getSignature();
                String[] names = sig.getParameterNames();
                Object[] args = jp.getArgs();
                for (int i = 0; i < names.length; i++) {
                    if (names[i].equals(opLog.repoIdParam()) && args[i] instanceof Long l) {
                        entry.setRepoId(l);
                        break;
                    }
                }
            }
            String detail = jp.getSignature().getName() + " " + Arrays.toString(jp.getArgs());
            entry.setDetail(detail.length() > 1000 ? detail.substring(0, 1000) : detail);
            if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
                HttpServletRequest req = attrs.getRequest();
                entry.setIp(req.getRemoteAddr());
            }
            logMapper.insert(entry);
        } catch (Exception e) {
            log.warn("记录操作日志失败", e);
        }
    }
}