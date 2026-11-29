package com.esmile.aop.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * @Description 方法级滑动窗口限流；超限抛 RateLimitExceededException
 * @Date 11/28/2026
 * @Created by nisran
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface RateLimit {

    /** 窗口内最大调用次数 */
    int limit();

    /** 窗口长度（秒） */
    int windowSeconds();
}
