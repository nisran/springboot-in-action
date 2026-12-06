package com.esmile.cloud.config;

import com.alibaba.csp.sentinel.annotation.aspectj.SentinelResourceAspect;
import com.alibaba.csp.sentinel.slots.block.degrade.DegradeRule;
import com.alibaba.csp.sentinel.slots.block.degrade.DegradeRuleManager;
import com.alibaba.csp.sentinel.slots.block.flow.FlowRule;
import com.alibaba.csp.sentinel.slots.block.flow.FlowRuleManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

import static com.alibaba.csp.sentinel.slots.block.RuleConstant.*;

/** 无 Dashboard/Nacos：规则启动时代码初始化；真实项目应接 Nacos 动态数据源持久化。 */
@Configuration
public class SentinelConfig {

    SentinelConfig() {
        FlowRule order = new FlowRule();
        order.setResource("order");
        order.setGrade(FLOW_GRADE_QPS);
        order.setCount(2);

        FlowRule webFlow = new FlowRule();
        webFlow.setResource("/cloud/sentinel/web/flow");
        webFlow.setGrade(FLOW_GRADE_QPS);
        webFlow.setCount(2);

        DegradeRule flaky = new DegradeRule();
        flaky.setResource("flaky");
        flaky.setGrade(DEGRADE_GRADE_EXCEPTION_RATIO);
        flaky.setCount(0.5);
        flaky.setMinRequestAmount(4);
        flaky.setStatIntervalMs(10_000);
        flaky.setTimeWindow(5);

        FlowRuleManager.loadRules(List.of(order, webFlow));
        DegradeRuleManager.loadRules(List.of(flaky));
    }

    /** 使 @SentinelResource 生效的切面。 */
    @Bean
    SentinelResourceAspect sentinelResourceAspect() {
        return new SentinelResourceAspect();
    }
}
