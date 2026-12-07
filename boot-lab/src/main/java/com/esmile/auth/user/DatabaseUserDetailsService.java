package com.esmile.auth.user;

import com.esmile.auth.model.LoginUser;
import com.esmile.shop.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

/**
 * 用户加载桥：Security 认证链 → shop 的 users 表（jpa.md §3）。
 * 登录与刷新都走这里，刷新时重查即"改角色最迟下次刷新生效"。
 */
@Service
@RequiredArgsConstructor
public class DatabaseUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        return userRepository.findByUsername(username)
                .map(u -> LoginUser.of(
                        String.valueOf(u.getId()),
                        u.getUsername(),
                        u.getPassword(),
                        u.isEnabled(),
                        u.getRoles()))
                .orElseThrow(() -> new UsernameNotFoundException("用户不存在: " + username));
    }
}
