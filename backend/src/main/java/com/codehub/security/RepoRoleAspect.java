package com.codehub.security;

import com.codehub.common.BizException;
import lombok.RequiredArgsConstructor;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.stereotype.Component;

/** 仓库级权限切面：在标注 @RequireRepoRole 的接口执行前统一鉴权 */
@Aspect
@Component
@RequiredArgsConstructor
public class RepoRoleAspect {
    private final PermissionService permissionService;

    @Before("@annotation(require)")
    public void check(JoinPoint jp, RequireRepoRole require) {
        MethodSignature sig = (MethodSignature) jp.getSignature();
        String[] names = sig.getParameterNames();
        Object[] args = jp.getArgs();
        Long repoId = null;
        for (int i = 0; i < names.length; i++) {
            if (names[i].equals(require.repoIdParam()) && args[i] instanceof Long l) {
                repoId = l;
                break;
            }
        }
        if (repoId == null) {
            throw new BizException(500, "权限校验失败：未找到参数 " + require.repoIdParam());
        }
        permissionService.check(repoId, require.value());
    }
}