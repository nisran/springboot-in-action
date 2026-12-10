package com.esmile.auth.service;

import com.esmile.auth.support.AuthContext;
import java.util.concurrent.CompletableFuture;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

/**
 * M5 异步取用户演示（spring-security.md §2）：eventExecutor 带 Delegating
 * SecurityContext 包装，@Async 线程里 AuthContext 取到的就是提交请求的用户。
 */
@Service
public class AdminService {

    @Async("eventExecutor")
    public CompletableFuture<String> usernameFromAsyncContext() {
        return CompletableFuture.completedFuture(AuthContext.requireCurrentUser().username());
    }
}
