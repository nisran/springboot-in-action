package com.esmile.web.config;

import com.esmile.web.interceptor.RequestIdInterceptor;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * @Description MVC 拦截器注册：requestId 最先，保证后续拦截器/日志有 MDC 可用
 * @Date 12/01/2026
 * @Created by nisran
 */
@Configuration
@RequiredArgsConstructor
public class WebMvcConfig implements WebMvcConfigurer {

    public static final int ORDER_REQUEST_ID = 0;

    private final RequestIdInterceptor requestIdInterceptor;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(requestIdInterceptor)
                .addPathPatterns("/**")
                .excludePathPatterns("/actuator/**")
                .order(ORDER_REQUEST_ID);
    }
}
