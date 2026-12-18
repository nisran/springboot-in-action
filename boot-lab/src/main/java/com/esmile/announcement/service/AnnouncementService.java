package com.esmile.announcement.service;

import com.esmile.announcement.entity.AnnouncementEntity;
import com.esmile.announcement.model.UpdateAnnouncementRequest;

/**
 * @Description 公告服务：Cache-Aside 编排落在这里（redis.md §6）
 * @Date 12/18/2026
 * @Created by nisran
 */
public interface AnnouncementService {

    AnnouncementEntity get(Long id);

    AnnouncementEntity update(Long id, UpdateAnnouncementRequest request);
}
