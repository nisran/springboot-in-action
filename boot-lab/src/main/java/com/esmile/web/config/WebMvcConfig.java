package com.esmile.web.config;

import com.esmile.web.interceptor.AccessLogInterceptor;
import com.esmile.web.interceptor.RequestIdInterceptor;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * @Description MVC 拦截器注册：requestId 最先，访问日志次之（afterCompletion 逆序保证日志有 MDC）
 * @Date 12/01/2026
 * @Created by nisran
 */
@Configuration
@RequiredArgsConstructor
public class WebMvcConfig implements WebMvcConfigurer {

    public static final int ORDER_REQUEST_ID = 0;
    public static final int ORDER_ACCESS_LOG = 10;

    private final RequestIdInterceptor requestIdInterceptor;
    private final AccessLogInterceptor accessLogInterceptor;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(requestIdInterceptor)
                .addPathPatterns("/**")
                .excludePathPatterns("/actuator/**")
                .order(ORDER_REQUEST_ID);
        registry.addInterceptor(accessLogInterceptor)
                .addPathPatterns("/**")
                .excludePathPatterns("/actuator/**", "/error")
                .order(ORDER_ACCESS_LOG);
    }
}
