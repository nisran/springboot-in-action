package com.esmile.aop.aspect;

import com.esmile.aop.annotation.RateLimit;
import com.esmile.aop.exception.RateLimitExceededException;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.lang.reflect.Method;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * @Description 限流：方法级滑动窗口，进目标方法前先计数；app.aop.rate-limit.enabled=false 可关
 * @Date 11/28/2026
 * @Created by nisran
 */
@Slf4j
@Aspect
@Component
@ConditionalOnProperty(prefix = "app.aop.rate-limit", name = "enabled", havingValue = "true", matchIfMissing = true)
public class RateLimitAspect {

    private final Map<String, Deque<Long>> windows = new ConcurrentHashMap<>();

    @Around("@annotation(com.esmile.aop.annotation.RateLimit)")
    public Object limit(ProceedingJoinPoint pjp) throws Throwable {
        Method method = ((MethodSignature) pjp.getSignature()).getMethod();
        RateLimit config = method.getAnnotation(RateLimit.class);
        long windowMs = config.windowSeconds() * 1000L;

        Deque<Long> window = windows.computeIfAbsent(
                method.getDeclaringClass().getName() + "#" + method.getName(),
                key -> new ArrayDeque<>());
        long now = System.currentTimeMillis();
        synchronized (window) {
            // 滑动窗口：先把滑出窗口的时间戳淘汰掉
            while (!window.isEmpty() && now - window.peekFirst() >= windowMs) {
                window.pollFirst();
            }
            if (window.size() >= config.limit()) {
                log.warn("[AOP限流] {} 已达窗口上限 {}/{}次/{}s",
                        method.getName(), window.size(), config.limit(), config.windowSeconds());
                throw new RateLimitExceededException(config.limit(), config.windowSeconds());
            }
            window.addLast(now);
        }
        return pjp.proceed();
    }
}
