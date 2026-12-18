package com.esmile.announcement.service.impl;

import com.esmile.announcement.cache.AnnouncementCache;
import com.esmile.announcement.cache.AnnouncementEvictStrategy;
import com.esmile.announcement.entity.AnnouncementEntity;
import com.esmile.announcement.model.UpdateAnnouncementRequest;
import com.esmile.announcement.repository.AnnouncementRepository;
import com.esmile.announcement.service.AnnouncementService;
import com.esmile.shop.enums.ErrorCode;
import com.esmile.shop.exception.BizException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/**
 * @Description Cache-Aside 编排核心：读 = miss 回源回填；写 = 先更新 DB 再删缓存（redis.md §6）
 * @Date 12/18/2026
 * @Created by nisran
 */
@Service
@RequiredArgsConstructor
public class AnnouncementServiceImpl implements AnnouncementService {

    private final AnnouncementRepository announcementRepository;
    private final AnnouncementCache announcementCache;
    private final AnnouncementEvictStrategy evictStrategy;

    @Override
    public AnnouncementEntity get(Long id) {
        AnnouncementEntity cached = announcementCache.get(id);
        if (cached != null) {
            return cached;
        }
        AnnouncementEntity fresh = announcementRepository.findById(id)
                .orElseThrow(() -> new BizException(ErrorCode.ANNOUNCEMENT_NOT_FOUND,
                        "公告不存在: id=" + id, HttpStatus.NOT_FOUND));
        announcementCache.put(fresh);   // 回填（404 不缓存——穿透是后续独立话题）
        return fresh;
    }

    @Override
    public AnnouncementEntity update(Long id, UpdateAnnouncementRequest request) {
        AnnouncementEntity existing = announcementRepository.findById(id)
                .orElseThrow(() -> new BizException(ErrorCode.ANNOUNCEMENT_NOT_FOUND,
                        "公告不存在: id=" + id, HttpStatus.NOT_FOUND));
        existing.setTitle(request.title());
        existing.setContent(request.content());
        existing.setEnabled(request.enabled());
        AnnouncementEntity saved = announcementRepository.save(existing);
        evictStrategy.afterDbUpdate(id);   // 写策略接管：aside=删一次；double-delete=延迟双删（redis.md §7）
        return saved;
    }
}
