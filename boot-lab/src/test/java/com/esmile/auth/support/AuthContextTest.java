package com.esmile.auth.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.esmile.auth.model.LoginUser;
import com.esmile.shop.enums.AppRole;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * AuthContext 三方法的语义（不启 Spring，直接操纵 ThreadLocal 上下文）；
 * 未认证场景对应匿名 principal（字符串，非 LoginUser）。
 */
class AuthContextTest {

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();   // 测试线程复用，必须清
    }

    @Test
    void currentUserReturnsLoginUserPrincipal() {
        LoginUser user = LoginUser.of("1", "admin", null, true, Set.of(AppRole.ROLE_ADMIN));
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities()));

        assertThat(AuthContext.currentUser()).isSameAs(user);
        assertThat(AuthContext.hasRole("ADMIN")).isTrue();
        assertThat(AuthContext.hasRole("USER")).isFalse();
    }

    @Test
    void currentUserNullWhenPrincipalIsNotLoginUser() {
        // 匿名认证的 principal 是字符串 "anonymousUser"，不是 LoginUser
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("anonymousUser", null, List.of()));

        assertThat(AuthContext.currentUser()).isNull();
        assertThat(AuthContext.hasRole("ADMIN")).isFalse();
    }

    @Test
    void requireCurrentUserThrowsUnauthorizedWhenUnauthenticated() {
        SecurityContextHolder.clearContext();

        assertThatThrownBy(AuthContext::requireCurrentUser)
                .isInstanceOf(AuthApiException.class)
                .satisfies(e -> assertThat(((AuthApiException) e).getCode())
                        .isEqualTo(AuthErrorCode.UNAUTHORIZED));
    }

    @Test
    void hasRoleAppendsRolePrefix() {
        LoginUser user = LoginUser.of("1", "admin", null, true, Set.of(AppRole.ROLE_ADMIN));
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null,
                        List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))));

        assertThat(AuthContext.hasRole("ADMIN")).isTrue();
    }
}
