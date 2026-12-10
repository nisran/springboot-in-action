package com.esmile.shop.config;

import java.util.concurrent.ThreadPoolExecutor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.task.DelegatingSecurityContextAsyncTaskExecutor;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/**
 * 积分专用线程池（shop.md §2）：积分发放与业务池隔离，订单洪峰不影响其他异步。
 * Delegating 包装把提交时的 SecurityContext 传播到池线程——积分审计归属下单用户；
 * 身份仅用于审计归因，禁止参与授权判断（快照不可撤销）。
 */
@Configuration
public class PointsAsyncConfig {

    @Bean
    public DelegatingSecurityContextAsyncTaskExecutor pointsExecutor() {
        ThreadPoolTaskExecutor delegate = new ThreadPoolTaskExecutor();
        delegate.setCorePoolSize(2);
        delegate.setMaxPoolSize(4);
        // LinkedBlockingQueue
        delegate.setQueueCapacity(200);
        delegate.setKeepAliveSeconds(60);
        delegate.setThreadNamePrefix("points-");
        // 池满时退回调用线程同步执行：订单已提交成功，不能因拒绝策略把异常抛给用户
        delegate.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        delegate.initialize();
        return new DelegatingSecurityContextAsyncTaskExecutor(delegate);
    }
}
