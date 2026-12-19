package com.esmile.announcement.service.impl;

import com.esmile.announcement.cache.AnnouncementCache;
import com.esmile.announcement.cache.AnnouncementEvictStrategy;
import com.esmile.announcement.entity.AnnouncementEntity;
import com.esmile.announcement.model.UpdateAnnouncementRequest;
import com.esmile.announcement.repository.AnnouncementRepository;
import com.esmile.announcement.service.AnnouncementService;
import com.esmile.shop.enums.ErrorCode;
import com.esmile.shop.exception.BizException;
import com.esmile.shop.lock.DistributedLock;
import java.time.Duration;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/**
 * @Description Cache-Aside 编排：读 = miss 回源回填；写 = 先更新 DB 再删缓存（redis.md §6）；
 *              getWithMutex = 击穿互斥锁重建：单人回源、旁人等待（redis.md §10）
 * @Date 12/18/2026
 * @Created by nisran
 */
@Slf4j
@Service
public class AnnouncementServiceImpl implements AnnouncementService {

    /** 等待回填节奏：50ms 一轮 × 10 轮 = 最多等 500ms，等不到直查 DB 兜底 */
    static final int MAX_WAIT_ROUNDS = 10;
    static final long WAIT_MS = 50;

    private final AnnouncementRepository announcementRepository;
    private final AnnouncementCache announcementCache;
    private final AnnouncementEvictStrategy evictStrategy;
    private final DistributedLock lock;
    private final Duration breakdownLockTtl;

    public AnnouncementServiceImpl(AnnouncementRepository announcementRepository,
                                   AnnouncementCache announcementCache,
                                   AnnouncementEvictStrategy evictStrategy,
                                   DistributedLock lock,
                                   @Value("${app.announcement.breakdown-lock-ttl:10s}") Duration breakdownLockTtl) {
        this.announcementRepository = announcementRepository;
        this.announcementCache = announcementCache;
        this.evictStrategy = evictStrategy;
        this.lock = lock;
        this.breakdownLockTtl = breakdownLockTtl;
    }

    @Override
    public AnnouncementEntity get(Long id) {
        AnnouncementEntity cached = announcementCache.get(id);
        if (cached != null) {
            return cached;
        }
        AnnouncementEntity fresh = loadFromDb(id);
        announcementCache.put(fresh);   // 回填（404 不缓存——穿透是后续独立话题）
        return fresh;
    }

    @Override
    public AnnouncementEntity getWithMutex(Long id) {
        AnnouncementEntity cached = announcementCache.get(id);
        if (cached != null) {
            return cached;
        }
        String lockKey = "lock:announcement:" + id;
        String token = UUID.randomUUID().toString();
        if (lock.tryLock(lockKey, token, breakdownLockTtl)) {
            try {
                cached = announcementCache.get(id);   // double check：排队期间可能已被回填
                if (cached != null) {
                    return cached;
                }
                AnnouncementEntity fresh = loadFromDb(id);
                announcementCache.put(fresh);
                return fresh;
            } finally {
                lock.unlock(lockKey, token);
            }
        }
        return waitForRefill(id, lockKey);
    }

    /** 没抢到锁：不碰 DB，等持有者回填；等不到兜底直查（不回填，回填归锁持有者） */
    private AnnouncementEntity waitForRefill(Long id, String lockKey) {
        log.info("BREAKDOWN-WAIT {} 已有人在重建，进入等待", lockKey);
        for (int round = 0; round < MAX_WAIT_ROUNDS; round++) {
            try {
                Thread.sleep(WAIT_MS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
            AnnouncementEntity cached = announcementCache.get(id);
            if (cached != null) {
                return cached;
            }
        }
        log.warn("BREAKDOWN-GIVEUP {} 等待超时，兜底直查 DB", lockKey);
        return loadFromDb(id);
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

    private AnnouncementEntity loadFromDb(Long id) {
        return announcementRepository.findById(id)
                .orElseThrow(() -> new BizException(ErrorCode.ANNOUNCEMENT_NOT_FOUND,
                        "公告不存在: id=" + id, HttpStatus.NOT_FOUND));
    }
}
