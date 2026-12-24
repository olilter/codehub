package com.codehub.aspect;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** 标注需要记录操作日志的接口 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface OpLog {
    /** 操作类型，如 CREATE_REPO / MERGE_PR */
    String action();

    /** 提供仓库id的参数名，为空则不关联仓库 */
    String repoIdParam() default "";
}