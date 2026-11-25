package com.housekeeping.common;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 操作日志注解，AOP 切面统一写入 sys_operation_log。
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface LogOperation {
    /** 模块名，如「康复计划」 */
    String module();

    /** 操作描述，如「创建计划」 */
    String action();
}
