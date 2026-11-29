package com.esmile.aop.exception;

/**
 * @Description 限流超限异常：切面抛出，控制器 @ExceptionHandler 转 429
 * @Date 11/28/2026
 * @Created by nisran
 */
public class RateLimitExceededException extends RuntimeException {

    private final int limit;
    private final int windowSeconds;

    public RateLimitExceededException(int limit, int windowSeconds) {
        super("请求过于频繁：%d 秒内最多 %d 次".formatted(windowSeconds, limit));
        this.limit = limit;
        this.windowSeconds = windowSeconds;
    }

    public int getLimit() {
        return limit;
    }

    public int getWindowSeconds() {
        return windowSeconds;
    }
}
