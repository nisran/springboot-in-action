package com.esmile.auth.model;

import com.esmile.shop.enums.AppRole;
import java.util.Collection;
import java.util.Set;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

/**
 * 框架眼中的登录用户（jpa.md §3）：userId 主键字符串化进 JWT sub；
 * roles 枚举名自带 ROLE_ 前缀，直接作为 authority。
 */
public record LoginUser(
        String userId,
        String username,
        String password,
        boolean enabled,
        Set<AppRole> roles) implements UserDetails {

    public static LoginUser of(String userId, String username, String password,
                               boolean enabled, Set<AppRole> roles) {
        return new LoginUser(userId, username, password, enabled,
                roles == null ? Set.of() : Set.copyOf(roles));
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return roles.stream().map(r -> new SimpleGrantedAuthority(r.name())).toList();
    }

    @Override
    public String getPassword() {
        return password;
    }

    @Override
    public String getUsername() {
        return username;
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    /** 不打印密码摘要（record 默认 toString 会带上 password）。 */
    @Override
    public String toString() {
        return "LoginUser[userId=%s, username=%s, enabled=%s, roles=%s]"
                .formatted(userId, username, enabled, roles);
    }
}
