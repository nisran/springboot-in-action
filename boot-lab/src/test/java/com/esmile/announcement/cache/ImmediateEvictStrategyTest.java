package com.esmile.announcement.cache;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * @Classname ImmediateEvictStrategyTest
 * @Description 即删策略 = Cache-Aside 现状：DB 提交后删一次
 * @Date 12/18/2026
 * @Created by nisran
 */
@ExtendWith(MockitoExtension.class)
class ImmediateEvictStrategyTest {

    @Mock
    private AnnouncementCache cache;
    @InjectMocks
    private ImmediateEvictStrategy strategy;

    @Test
    void evictsExactlyOnceAfterDbUpdate() {
        strategy.afterDbUpdate(1L);

        verify(cache).evict(1L);
        verifyNoMoreInteractions(cache);
    }
}
