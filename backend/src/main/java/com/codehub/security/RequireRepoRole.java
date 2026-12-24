package com.codehub.security;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 仓库级权限校验：AOP切面从方法参数中取 repoId，
 * 校验当前用户在该仓库的角色不低于 value 指定级别。
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface RequireRepoRole {
    RepoRole value() default RepoRole.GUEST;

    /** 提供仓库id的参数名，默认 repoId */
    String repoIdParam() default "repoId";
}