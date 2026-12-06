package com.esmile.cloud.web;

import com.alibaba.csp.sentinel.Entry;
import com.alibaba.csp.sentinel.SphU;
import com.alibaba.csp.sentinel.slots.block.BlockException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.servlet.HandlerInterceptor;

/** Web 入口埋点：请求路径即资源名，被限流则回 429 {code,message}。 */
public class SentinelWebInterceptor implements HandlerInterceptor {

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        String resource = request.getRequestURI();
        Entry entry = null;
        try {
            entry = SphU.entry(resource);
            return true;
        } catch (BlockException e) {
            response.setStatus(429);
            response.setContentType("application/json;charset=UTF-8");
            response.getWriter().write(
                    "{\"code\":\"SENTINEL_BLOCKED\",\"message\":\"web flow limit on " + resource + "\"}");
            return false;
        } finally {
            if (entry != null) {
                entry.exit();
            }
        }
    }
}
