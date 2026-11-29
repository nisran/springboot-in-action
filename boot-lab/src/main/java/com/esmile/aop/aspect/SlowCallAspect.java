package com.esmile.aop.aspect;

import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * @Description 性能监控：>200ms 打 WARN。@Order(1) 最外层，计时含内层切面开销；app.aop.slow-call.enabled=false 可关
 * @Date 11/28/2026
 * @Created by nisran
 */
@Slf4j
@Order(1)
@Aspect
@Component
@ConditionalOnProperty(prefix = "app.aop.slow-call", name = "enabled", havingValue = "true", matchIfMissing = true)
public class SlowCallAspect {

    /** 慢调用阈值（ms） */
    static final long THRESHOLD_MS = 200;

    @Around("execution(* com.esmile..service..*(..))")
    public Object monitor(ProceedingJoinPoint pjp) throws Throwable {
        MethodSignature signature = (MethodSignature) pjp.getSignature();
        long start = System.nanoTime();
        try {
            return pjp.proceed();
        } finally {
            long ms = elapsedMs(start);
            if (ms > THRESHOLD_MS) {
                log.warn("[AOP监控] 慢调用告警 {} 耗时={}ms（阈值={}ms）",
                        signature.toShortString(), ms, THRESHOLD_MS);
            }
        }
    }

    private static long elapsedMs(long startNanos) {
        return (System.nanoTime() - startNanos) / 1_000_000;
    }
}
