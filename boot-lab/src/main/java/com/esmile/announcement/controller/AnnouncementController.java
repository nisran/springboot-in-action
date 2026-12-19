package com.esmile.announcement.controller;

import com.esmile.announcement.entity.AnnouncementEntity;
import com.esmile.announcement.model.UpdateAnnouncementRequest;
import com.esmile.announcement.service.AnnouncementService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * @Description 公告资源接口：GET 登录即可，PUT 限 ADMIN（announcement.md §2）
 * @Date 12/18/2026
 * @Created by nisran
 */
@RestController
@RequiredArgsConstructor
public class AnnouncementController {

    private final AnnouncementService announcementService;

    @GetMapping("/api/announcements/{id}")
    public AnnouncementEntity get(@PathVariable Long id) {
        return announcementService.get(id);
    }

    /** 教学演示：击穿互斥锁重建读路径，与上面普通 GET 的 Cache-Aside 对比（redis.md §10） */
    @GetMapping("/api/announcements/{id}/breakdown")
    public AnnouncementEntity getWithMutex(@PathVariable Long id) {
        return announcementService.getWithMutex(id);
    }

    @PutMapping("/api/announcements/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public AnnouncementEntity update(@PathVariable Long id, @Valid @RequestBody UpdateAnnouncementRequest request) {
        return announcementService.update(id, request);
    }
}
