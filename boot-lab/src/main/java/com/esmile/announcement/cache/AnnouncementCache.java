package com.esmile.announcement.cache;

import com.esmile.announcement.entity.AnnouncementEntity;

/**
 * @Description 公告缓存原语：get/put/evict 三件套，命中打日志（redis.md §6）
 * @Date 12/18/2026
 * @Created by nisran
 */
public interface AnnouncementCache {

    /** 命中返回实体并打 HIT；未命中返回 null 并打 MISS——回源与否由 Service 编排 */
    AnnouncementEntity get(Long id);

    void put(AnnouncementEntity announcement);

    void evict(Long id);
}
