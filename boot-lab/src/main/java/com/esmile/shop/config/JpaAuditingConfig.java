package com.esmile.shop.config;

import java.util.Optional;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.AuditorAware;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;

/**
 * @Description 开启 JPA Auditing：四注解的填值入口
 * @Date 12/7/2026
 * @Created by nisran
 */
@Configuration
@EnableJpaAuditing(auditorAwareRef = "auditorProvider")
public class JpaAuditingConfig {

    /**
     * 审计人 = 当前认证 principal（UserDetails.username）；无认证上下文 fallback "system"。
     * 异步线程（DelegatingSecurityContext 包装的池）传播的上下文同样生效——身份仅用于审计归因。
     */
    @Bean
    public AuditorAware<String> auditorProvider() {
        return () -> {
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            return auth != null && auth.getPrincipal() instanceof UserDetails user
                    ? Optional.of(user.getUsername())
                    : Optional.of("system");
        };
    }
}
