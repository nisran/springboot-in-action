package com.esmile.aop.controller;

import com.esmile.aop.demo.FailDemoService;
import com.esmile.aop.exception.RateLimitExceededException;
import com.esmile.shop.enums.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * @Description 限流演示接口：经代理直连，第二次 429
 * @Date 11/28/2026
 * @Created by nisran
 */
@Slf4j
@RestController
@RequestMapping("/aop/rate-limit")
@RequiredArgsConstructor
public class RateLimitDemoController {

    private final FailDemoService failDemoService;

    /** 经代理调用 guarded：第二次 429 */
    @GetMapping
    public String call(@RequestParam String name) {
        return failDemoService.guarded(name);
    }

    @ExceptionHandler(RateLimitExceededException.class)
    @ResponseStatus(HttpStatus.TOO_MANY_REQUESTS)
    public Map<String, String> onRateLimited(RateLimitExceededException e) {
        return Map.of("code", ErrorCode.RATE_LIMITED.name(), "message", e.getMessage());
    }
}
