package com.esmile.aop.aspect;

import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.Arrays;

/**
 * @Description 日志切面：入参/出参/耗时/异常。@Order(2) 在 SlowCall 内层；app.aop.log.enabled=false 可关
 * @Date 11/28/2026
 * @Created by nisran
 */
@Slf4j
@Order(2)
@Aspect
@Component
@ConditionalOnProperty(prefix = "app.aop.log", name = "enabled", havingValue = "true", matchIfMissing = true)
public class LogAspect {

    @Around("@annotation(com.esmile.aop.annotation.Loggable)")
    public Object logAround(ProceedingJoinPoint pjp) throws Throwable {
        MethodSignature signature = (MethodSignature) pjp.getSignature();
        long start = System.nanoTime();
        log.info("[AOP日志] 进入 {} args={}", signature.toShortString(), Arrays.toString(pjp.getArgs()));
        try {
            Object result = pjp.proceed();
            log.info("[AOP日志] 离开 {} 耗时={}ms 返回={}",
                    signature.toShortString(), elapsedMs(start), result);
            return result;
        } catch (Throwable t) {
            log.warn("[AOP日志] 异常 {} 耗时={}ms ex={}",
                    signature.toShortString(), elapsedMs(start), t.getClass().getSimpleName());
            throw t;
        }
    }

    private static long elapsedMs(long startNanos) {
        return (System.nanoTime() - startNanos) / 1_000_000;
    }
}
