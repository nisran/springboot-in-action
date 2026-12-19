package com.esmile.announcement.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.esmile.announcement.cache.AnnouncementCache;
import com.esmile.announcement.cache.AnnouncementEvictStrategy;
import com.esmile.announcement.entity.AnnouncementEntity;
import com.esmile.announcement.repository.AnnouncementRepository;
import com.esmile.shop.lock.DistributedLock;
import java.time.Duration;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * @Classname AnnouncementServiceImplMutexTest
 * @Description 击穿互斥锁重建编排：命中不抢锁 / 单人回源带 double check / 旁人等待捡回填 / 超时兜底直查（redis.md §10）
 * @Date 12/19/2026
 * @Created by nisran
 */
@ExtendWith(MockitoExtension.class)
class AnnouncementServiceImplMutexTest {

    private static final Long ID = 1L;
    private static final String LOCK_KEY = "lock:announcement:" + ID;
    private static final Duration LOCK_TTL = Duration.ofSeconds(10);

    @Mock
    private AnnouncementRepository announcementRepository;
    @Mock
    private AnnouncementCache announcementCache;
    @Mock
    private AnnouncementEvictStrategy evictStrategy;
    @Mock
    private DistributedLock lock;

    private AnnouncementServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new AnnouncementServiceImpl(announcementRepository, announcementCache,
                evictStrategy, lock, LOCK_TTL);
    }

    @Test
    void hitSkipsLockAndDb() {
        AnnouncementEntity cached = entity(ID);
        when(announcementCache.get(ID)).thenReturn(cached);

        assertThat(service.getWithMutex(ID)).isSameAs(cached);

        verifyNoInteractions(lock, announcementRepository);
    }

    @Test
    void lockHolderRefillsAfterDoubleCheckMiss() {
        when(announcementCache.get(ID)).thenReturn(null, (AnnouncementEntity) null);   // 首读 miss + double check 仍 miss
        AnnouncementEntity fresh = entity(ID);
        when(announcementRepository.findById(ID)).thenReturn(Optional.of(fresh));
        when(lock.tryLock(eq(LOCK_KEY), anyString(), eq(LOCK_TTL))).thenReturn(true);

        assertThat(service.getWithMutex(ID)).isSameAs(fresh);

        InOrder inOrder = inOrder(lock, announcementRepository, announcementCache);
        inOrder.verify(lock).tryLock(eq(LOCK_KEY), anyString(), eq(LOCK_TTL));
        inOrder.verify(announcementRepository).findById(ID);
        inOrder.verify(announcementCache).put(fresh);   // 回填归锁持有者
        inOrder.verify(lock).unlock(eq(LOCK_KEY), anyString());   // finally 凭同一 token 释放
    }

    @Test
    void doubleCheckHitSkipsDb() {
        AnnouncementEntity refilled = entity(ID);
        when(announcementCache.get(ID)).thenReturn(null, refilled);   // 首读 miss，排队期间别人已回填
        when(lock.tryLock(eq(LOCK_KEY), anyString(), eq(LOCK_TTL))).thenReturn(true);

        assertThat(service.getWithMutex(ID)).isSameAs(refilled);

        verifyNoInteractions(announcementRepository);
        verify(announcementCache, never()).put(any());
        verify(lock).unlock(eq(LOCK_KEY), anyString());
    }

    @Test
    void waiterPicksUpRefillWithoutTouchingDb() {
        when(lock.tryLock(eq(LOCK_KEY), anyString(), eq(LOCK_TTL))).thenReturn(false);
        AnnouncementEntity refilled = entity(ID);
        when(announcementCache.get(ID)).thenReturn(null, refilled);   // 首读 miss，一轮等待后捡到回填

        assertThat(service.getWithMutex(ID)).isSameAs(refilled);

        verifyNoInteractions(announcementRepository);
        verify(lock, never()).unlock(anyString(), anyString());   // 没抢到锁就不释放
    }

    @Test
    void waiterFallsBackToDbWhenNeverRefilled() {
        when(lock.tryLock(eq(LOCK_KEY), anyString(), eq(LOCK_TTL))).thenReturn(false);
        when(announcementCache.get(ID)).thenReturn(null);   // 一直等不到回填（~500ms 后兜底）
        AnnouncementEntity fresh = entity(ID);
        when(announcementRepository.findById(ID)).thenReturn(Optional.of(fresh));

        assertThat(service.getWithMutex(ID)).isSameAs(fresh);

        verify(announcementCache, never()).put(any());   // 兜底只保可用性，不回填
        verify(lock, never()).unlock(anyString(), anyString());
    }

    private AnnouncementEntity entity(Long id) {
        AnnouncementEntity entity = new AnnouncementEntity("维护公告", "内容", true);
        entity.setId(id);
        return entity;
    }
}
