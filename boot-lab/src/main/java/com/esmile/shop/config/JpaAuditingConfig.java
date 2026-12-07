package com.esmile.shop.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.AuditorAware;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

import java.util.Optional;

/**
 * @Description 开启 JPA Auditing：四注解的填值入口
 * @Date 12/7/2026
 * @Created by nisran
 */
@Configuration
@EnableJpaAuditing(auditorAwareRef = "auditorProvider")
public class JpaAuditingConfig {

    /** 无认证体系暂落 "system"；Security 进场后改为 SecurityContextHolder 取当前人（08 笔记链第 09 章） */
    @Bean
    public AuditorAware<String> auditorProvider() {
        return () -> Optional.of("system");
    }
}
