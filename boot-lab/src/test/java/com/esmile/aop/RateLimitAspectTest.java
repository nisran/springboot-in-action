package com.esmile.aop;

import com.esmile.aop.demo.FailDemoService;
import com.esmile.aop.exception.RateLimitExceededException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * @Classname RateLimitAspectTest
 * @Description 限流：经代理直连第一次放行、第二次 429 语义。
 * 单方法覆盖——滑动窗口在切面实例里跨测试共享，拆方法会互相污染
 * @Date 11/29/2026
 * @Created by nisran
 */
@SpringBootTest
class RateLimitAspectTest {

    @Autowired
    private FailDemoService failDemoService;

    @Test
    void directIsLimited() {
        assertDoesNotThrow(() -> failDemoService.guarded("a"));

        RateLimitExceededException e = assertThrows(RateLimitExceededException.class,
                () -> failDemoService.guarded("a"));
        assertThat(e.getLimit()).isEqualTo(1);
        assertThat(e.getWindowSeconds()).isEqualTo(2);
    }
}
