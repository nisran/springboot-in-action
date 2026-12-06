package com.esmile.cloud.controller;

import com.alibaba.csp.sentinel.annotation.SentinelResource;
import com.alibaba.csp.sentinel.slots.block.BlockException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 三种埋点对照：web 拦截器 / @SentinelResource 流控 / @SentinelResource 熔断。 */
@RestController
public class SentinelController {

    /** Web 埋点落点：本身无逻辑，验证拦截器限流（QPS=2 前两个放行，后续 429）。 */
    @GetMapping("/cloud/sentinel/web/flow")
    public String webFlow() {
        return "ok";
    }

    /** 流控 QPS=2：快速连打看 blockHandler 生效。 */
    @SentinelResource(value = "order", blockHandler = "orderBlocked")
    @GetMapping("/cloud/sentinel/res/order")
    public String order() {
        return "ok";
    }

    public String orderBlocked(BlockException e) {
        return "blocked by flow rule (QPS=2): " + e.getClass().getSimpleName();
    }

    /** 熔断（异常比例）：连打 ?fail=true 触发熔断；fallback 兜业务异常（返降级值），blockHandler 兜规则拦截。 */
    @SentinelResource(value = "flaky", blockHandler = "flakyBlocked", fallback = "flakyFallback")
    @GetMapping("/cloud/sentinel/res/flaky")
    public String flaky(@RequestParam(defaultValue = "false") boolean fail) {
        if (fail) {
            throw new IllegalStateException("boom");
        }
        return "ok";
    }

    public String flakyBlocked(boolean fail, BlockException e) {
        return "breaker open (exception ratio > 50%), half-open probe in 5s";
    }

    public String flakyFallback(boolean fail, Throwable t) {
        return "fallback (business degraded): " + t.getMessage();
    }
}
