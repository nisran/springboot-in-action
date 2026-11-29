package com.esmile.aop.demo;

import com.esmile.aop.annotation.Loggable;
import com.esmile.aop.annotation.RateLimit;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * @Description AOP 演示服务：guarded 带 @RateLimit(1次/2s)，经代理直连第二次必 429
 * @Date 11/28/2026
 * @Created by nisran
 */
@Slf4j
@Service
public class FailDemoService {

    @RateLimit(limit = 1, windowSeconds = 2)
    @Loggable
    public String guarded(String name) {
        return "guarded:" + name;
    }
}
