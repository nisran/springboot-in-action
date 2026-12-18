package com.esmile.announcement.cache;

import java.time.Duration;
import java.time.Instant;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.stereotype.Component;

/**
 * @Description 延迟双删（redis.md §7）：第一删照旧 + Δms 后第二删，清掉回填窗口里的旧值——只减窗不消除
 * @Date 12/18/2026
 * @Created by nisran
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "app.announcement.write-strategy", havingValue = "double-delete")
public class DelayedDoubleEvictStrategy implements AnnouncementEvictStrategy {

    private final AnnouncementCache cache;
    private final TaskScheduler scheduler;
    private final Duration delay;

    public DelayedDoubleEvictStrategy(AnnouncementCache cache, TaskScheduler scheduler,
                                      @Value("${app.announcement.double-delete-delay:500ms}") Duration delay) {
        this.cache = cache;
        this.scheduler = scheduler;
        this.delay = delay;
    }

    @Override
    public void afterDbUpdate(Long id) {
        cache.evict(id);                                    // 第一删：常规 Cache-Aside 路径
        log.info("调度二次删除 announcement:{} Δ={}ms", id, delay.toMillis());
        // Framework 7 的 TaskScheduler 只剩 Instant/Trigger 重载，Duration 版已删
        scheduler.schedule(() -> cache.evict(id), Instant.now().plus(delay));   // 第二删：清窗口内回填的旧值
    }
}
