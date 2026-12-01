package com.esmile.web.interceptor;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.UUID;
import java.util.regex.Pattern;

/**
 * @Description 请求 ID：透传/生成 X-Request-Id，写 MDC 与响应头，请求结束清理
 * @Date 12/01/2026
 * @Created by nisran
 */
@Component
public class RequestIdInterceptor implements HandlerInterceptor {

    public static final String HEADER = "X-Request-Id";
    public static final String MDC_KEY = "requestId";
    /** request attribute：/error 二次 dispatch 时复用同一个 ID */
    public static final String ATTR = RequestIdInterceptor.class.getName() + ".requestId";

    /** 防日志注入：只允许安全字符，最长 64 */
    private static final Pattern VALID = Pattern.compile("[A-Za-z0-9._-]{1,64}");

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String requestId = resolve(request);
        request.setAttribute(ATTR, requestId);
        MDC.put(MDC_KEY, requestId);
        response.setHeader(HEADER, requestId);
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        MDC.remove(MDC_KEY);
    }

    private String resolve(HttpServletRequest request) {
        Object existing = request.getAttribute(ATTR);
        if (existing instanceof String value && VALID.matcher(value).matches()) {
            return value;
        }
        String incoming = request.getHeader(HEADER);
        if (incoming != null && VALID.matcher(incoming).matches()) {
            return incoming;
        }
        return UUID.randomUUID().toString().replace("-", "");
    }
}
