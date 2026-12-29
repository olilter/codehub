package com.codehub.aspect;

import com.codehub.entity.Issue;
import com.codehub.entity.OperationLog;
import com.codehub.entity.PullRequest;
import com.codehub.mapper.IssueMapper;
import com.codehub.mapper.OperationLogMapper;
import com.codehub.mapper.PullRequestMapper;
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

import java.util.Map;

/** AOP操作日志切面：关键行为成功后异步落库，失败不影响业务 */
@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class OpLogAspect {
    private final OperationLogMapper logMapper;
    private final PullRequestMapper prMapper;
    private final IssueMapper issueMapper;

    @AfterReturning(pointcut = "@annotation(opLog)", returning = "returnObj")
    public void record(JoinPoint jp, OpLog opLog, Object returnObj) {
        try {
            OperationLog entry = new OperationLog();
            entry.setUserId(UserContext.userId());
            entry.setUsername(UserContext.username());
            entry.setAction(opLog.action());
            MethodSignature sig = (MethodSignature) jp.getSignature();
            String[] names = sig.getParameterNames();
            Object[] args = jp.getArgs();
            if (!opLog.repoIdParam().isEmpty()) {
                for (int i = 0; i < names.length; i++) {
                    if (names[i].equals(opLog.repoIdParam()) && args[i] instanceof Long l) {
                        entry.setRepoId(l);
                        break;
                    }
                }
            }
            // 创建类接口无 repoId 入参：从返回值里的仓库 id 回填（如 CREATE_REPO）
            if (entry.getRepoId() == null && opLog.action().endsWith("_REPO")
                    && returnObj instanceof com.codehub.common.Result<?> res
                    && res.getData() instanceof Map<?, ?> map && map.get("id") instanceof Long rid) {
                entry.setRepoId(rid);
            }
            // PR/Issue 操作的路径参数是 prId/issueId，反查所属仓库，保证仓库日志页可见
            if (entry.getRepoId() == null) {
                for (int i = 0; i < names.length; i++) {
                    if (!(args[i] instanceof Long id)) {
                        continue;
                    }
                    if (names[i].equals("prId")) {
                        PullRequest pr = prMapper.selectById(id);
                        if (pr != null) entry.setRepoId(pr.getRepoId());
                        break;
                    }
                    if (names[i].equals("issueId")) {
                        Issue issue = issueMapper.selectById(id);
                        if (issue != null) entry.setRepoId(issue.getRepoId());
                        break;
                    }
                }
            }
            String detail = jp.getSignature().getName() + " " + sanitizedArgs(names, args);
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

    /** 敏感参数脱敏、长文本截断，避免日志成为二次泄露面 */
    private static String sanitizedArgs(String[] names, Object[] args) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < args.length; i++) {
            if (i > 0) sb.append(", ");
            String n = names[i].toLowerCase();
            if (n.contains("password") || n.contains("token") || n.contains("secret") || n.contains("apikey")) {
                sb.append("***");
            } else if (args[i] instanceof String s) {
                sb.append(s.length() > 120 ? s.substring(0, 120) + "…" : s);
            } else {
                sb.append(args[i]);
            }
        }
        return sb.append("]").toString();
    }
}