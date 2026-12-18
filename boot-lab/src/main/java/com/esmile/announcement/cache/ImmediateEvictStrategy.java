package com.esmile.announcement.cache;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * @Description 即删策略 = Cache-Aside 现状（redis.md §7）：先更 DB 后删缓存，删一次；缺省命中
 * @Date 12/18/2026
 * @Created by nisran
 */
@Component
@ConditionalOnProperty(name = "app.announcement.write-strategy", havingValue = "aside", matchIfMissing = true)
public class ImmediateEvictStrategy implements AnnouncementEvictStrategy {

    private final AnnouncementCache cache;

    public ImmediateEvictStrategy(AnnouncementCache cache) {
        this.cache = cache;
    }

    @Override
    public void afterDbUpdate(Long id) {
        cache.evict(id);
    }
}
