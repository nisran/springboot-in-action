package com.esmile.announcement.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.esmile.announcement.cache.AnnouncementCache;
import com.esmile.announcement.cache.AnnouncementEvictStrategy;
import com.esmile.announcement.entity.AnnouncementEntity;
import com.esmile.announcement.model.UpdateAnnouncementRequest;
import com.esmile.announcement.repository.AnnouncementRepository;
import com.esmile.announcement.service.impl.AnnouncementServiceImpl;
import com.esmile.shop.exception.BizException;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * @Classname AnnouncementServiceImplTest
 * @Description Cache-Aside 编排：miss 回源回填 / hit 不碰库 / 404 不缓存 / 先 DB 后删缓存（redis.md §6）
 * @Date 12/18/2026
 * @Created by nisran
 */
@ExtendWith(MockitoExtension.class)
class AnnouncementServiceImplTest {

    @Mock
    private AnnouncementRepository announcementRepository;
    @Mock
    private AnnouncementCache announcementCache;
    @Mock
    private AnnouncementEvictStrategy evictStrategy;
    @InjectMocks
    private AnnouncementServiceImpl announcementService;

    @Test
    void missGoesToDbAndBackfills() {
        when(announcementCache.get(1L)).thenReturn(null);
        AnnouncementEntity fresh = entity(1L, "维护公告", "内容", true);
        when(announcementRepository.findById(1L)).thenReturn(Optional.of(fresh));

        AnnouncementEntity result = announcementService.get(1L);

        assertThat(result).isSameAs(fresh);
        verify(announcementCache).put(fresh);   // 回填
    }

    @Test
    void hitSkipsDb() {
        AnnouncementEntity cached = entity(1L, "维护公告", "内容", true);
        when(announcementCache.get(1L)).thenReturn(cached);

        AnnouncementEntity result = announcementService.get(1L);

        assertThat(result).isSameAs(cached);
        verifyNoInteractions(announcementRepository);
        verify(announcementCache, never()).put(any());
    }

    @Test
    void notFoundIsNotCached() {
        when(announcementCache.get(1L)).thenReturn(null);
        when(announcementRepository.findById(1L)).thenReturn(Optional.empty());

        BizException e = assertThrows(BizException.class, () -> announcementService.get(1L));

        assertThat(e.getCode()).isEqualTo("ANNOUNCEMENT_NOT_FOUND");
        verify(announcementCache, never()).put(any());   // 404 不缓存——穿透是后续独立话题
    }

    @Test
    void updateSavesDbThenRunsEvictStrategy() {
        AnnouncementEntity existing = entity(1L, "旧标题", "旧内容", true);
        when(announcementRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(announcementRepository.save(existing)).thenReturn(existing);

        AnnouncementEntity result = announcementService.update(1L,
                new UpdateAnnouncementRequest("新标题", "新内容", false));

        assertThat(result.getTitle()).isEqualTo("新标题");
        assertThat(result.isEnabled()).isFalse();
        InOrder inOrder = inOrder(announcementRepository, evictStrategy);
        inOrder.verify(announcementRepository).save(existing);   // 先更新 DB
        inOrder.verify(evictStrategy).afterDbUpdate(1L);        // 再跑写策略（aside=删一次 / double-delete=双删）
    }

    @Test
    void updateNotFoundEvictsNothing() {
        when(announcementRepository.findById(1L)).thenReturn(Optional.empty());

        assertThrows(BizException.class, () ->
                announcementService.update(1L, new UpdateAnnouncementRequest("新标题", "新内容", true)));

        verify(announcementRepository, never()).save(any());
        verifyNoInteractions(announcementCache);
        verifyNoInteractions(evictStrategy);
    }

    private AnnouncementEntity entity(Long id, String title, String content, boolean enabled) {
        AnnouncementEntity entity = new AnnouncementEntity(title, content, enabled);
        entity.setId(id);
        return entity;
    }
}
