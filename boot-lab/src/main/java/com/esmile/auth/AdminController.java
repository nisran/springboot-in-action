package com.esmile.auth;

import com.esmile.auth.model.LoginUser;
import com.esmile.auth.service.AdminService;
import com.esmile.auth.support.AuthContext;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 权限演示端点（PRD §8.5）：@PreAuthorize 方法级授权（ROLE_USER → 403，ROLE_ADMIN → 200）；
 * body 同时给同步（AuthContext）与异步（eventExecutor 传播）两条取值路的结果。
 */
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {

    private final AdminService adminService;

    @GetMapping("/dashboard")
    @PreAuthorize("hasRole('ADMIN')")
    public Map<String, String> dashboard() {
        LoginUser user = AuthContext.requireCurrentUser();
        return Map.of(
                "username", user.username(),
                // 演示端点才 join：真实业务应让异步结果独立返回，不阻塞调用线程
                "asyncUsername", adminService.usernameFromAsyncContext().join());
    }
}
