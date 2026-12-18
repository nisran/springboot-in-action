package com.esmile.announcement.cache;

/**
 * @Description 公告写路径的缓存动作策略：DB 提交之后做什么（redis.md §7）；读路径与缓存原语两版共用
 * @Date 12/18/2026
 * @Created by nisran
 */
public interface AnnouncementEvictStrategy {

    void afterDbUpdate(Long id);
}
