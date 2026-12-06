package com.esmile.cloud.config;

import com.esmile.cloud.web.SentinelWebInterceptor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** 只拦 Sentinel web 演示路径，不影响其他端点。 */
@Configuration
public class SentinelWebConfig implements WebMvcConfigurer {

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new SentinelWebInterceptor())
                .addPathPatterns("/cloud/sentinel/web/**");
    }
}
