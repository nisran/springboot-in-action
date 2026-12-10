package com.esmile.auth.support;

import com.esmile.auth.model.LoginUser;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * 全局取当前用户（spring-security.md §7）：Controller 用 @AuthenticationPrincipal，
 * Service/异步线程用这里。异步线程能取到的前提 = 提交侧 executor 是
 * SecurityConfig#eventExecutor（DelegatingSecurityContext 包装，§2）。
 */
public final class AuthContext {

    private AuthContext() {
    }

    /** 当前登录用户；未认证或 principal 非 LoginUser（匿名）→ null。 */
    public static LoginUser currentUser() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getPrincipal() instanceof LoginUser user ? user : null;
    }

    /** 必须已认证，否则抛 401 UNAUTHORIZED（AuthExceptionHandler 统一出 {code,message}）。 */
    public static LoginUser requireCurrentUser() {
        LoginUser user = currentUser();
        if (user == null) {
            throw new AuthApiException(HttpStatus.UNAUTHORIZED, AuthErrorCode.UNAUTHORIZED);
        }
        return user;
    }

    /** 角色判断，内部补 ROLE_ 前缀：调用方写 hasRole("ADMIN")。 */
    public static boolean hasRole(String role) {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_" + role));
    }
}
