package com.esmile.announcement.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

/**
 * @Description 公告缓存装配（redis.md §7）：二次删除调度器仅在 double-delete 策略下创建
 * @Date 12/18/2026
 * @Created by nisran
 */
@Configuration
public class AnnouncementCacheConfig {

    @Bean
    @ConditionalOnProperty(name = "app.announcement.write-strategy", havingValue = "double-delete")
    public ThreadPoolTaskScheduler announcementEvictScheduler() {
        ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();
        scheduler.setPoolSize(1);
        scheduler.setThreadNamePrefix("ann-evict-");
        scheduler.setDaemon(true);
        return scheduler;
    }
}
