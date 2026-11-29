package com.esmile.aop;

import com.esmile.aop.aspect.LogAspect;
import com.esmile.aop.aspect.MaskAspect;
import com.esmile.aop.aspect.RateLimitAspect;
import com.esmile.aop.aspect.SlowCallAspect;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * @Classname AopToggleTest
 * @Description 切面开关：app.aop.*.enabled=false 时对应切面 Bean 不注册
 * @Date 11/29/2026
 * @Created by nisran
 */
@SpringBootTest(properties = {
        "app.aop.log.enabled=false",
        "app.aop.slow-call.enabled=false",
        "app.aop.mask.enabled=false",
        "app.aop.rate-limit.enabled=false"})
class AopToggleTest {

    @Autowired
    private ApplicationContext ctx;

    @Test
    void aspectsAbsentWhenDisabled() {
        assertThat(ctx.getBeanNamesForType(LogAspect.class)).isEmpty();
        assertThat(ctx.getBeanNamesForType(SlowCallAspect.class)).isEmpty();
        assertThat(ctx.getBeanNamesForType(MaskAspect.class)).isEmpty();
        assertThat(ctx.getBeanNamesForType(RateLimitAspect.class)).isEmpty();
    }
}
