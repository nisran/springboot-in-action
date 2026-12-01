package com.esmile.web.interceptor;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * @Description 访问日志：每请求一行 method/URI/status/耗时，控制台输出不落库
 * @Date 12/01/2026
 * @Created by nisran
 */
@Slf4j
@Component
public class AccessLogInterceptor implements HandlerInterceptor {

    public static final String START_ATTR = AccessLogInterceptor.class.getName() + ".startNanos";

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        request.setAttribute(START_ATTR, System.nanoTime());
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        Object start = request.getAttribute(START_ATTR);
        long costMs = start instanceof Long nanos ? (System.nanoTime() - nanos) / 1_000_000 : -1;
        log.info("[API] {} {} -> {} in {}ms{}", request.getMethod(), request.getRequestURI(),
                response.getStatus(), costMs, ex == null ? "" : " ex=" + ex.getClass().getSimpleName());
    }
}
