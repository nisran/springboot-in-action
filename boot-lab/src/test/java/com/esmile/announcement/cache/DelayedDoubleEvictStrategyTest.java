package com.esmile.announcement.cache;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;

import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.scheduling.TaskScheduler;

/**
 * @Classname DelayedDoubleEvictStrategyTest
 * @Description 双删编排：第一删立即、第二删调度 Δ 后执行（redis.md §7）
 * @Date 12/18/2026
 * @Created by nisran
 */
@ExtendWith(MockitoExtension.class)
class DelayedDoubleEvictStrategyTest {

    @Mock
    private AnnouncementCache cache;
    @Mock
    private TaskScheduler scheduler;

    private DelayedDoubleEvictStrategy strategy;

    @BeforeEach
    void setUp() {
        strategy = new DelayedDoubleEvictStrategy(cache, scheduler, Duration.ofMillis(500));
    }

    @Test
    void firstEvictImmediatelyThenSchedulesSecond() {
        Instant before = Instant.now();
        strategy.afterDbUpdate(1L);

        InOrder inOrder = inOrder(cache, scheduler);
        ArgumentCaptor<Runnable> second = ArgumentCaptor.forClass(Runnable.class);
        ArgumentCaptor<Instant> fireAt = ArgumentCaptor.forClass(Instant.class);
        inOrder.verify(cache).evict(1L);   // 第一删立即
        inOrder.verify(scheduler).schedule(second.capture(), fireAt.capture());
        // Δ≈500ms：Framework 7 只有 Instant 重载，校验落点在 [450, 600)ms 窗口内
        assertThat(fireAt.getValue()).isBetween(before.plusMillis(450), before.plusMillis(600));
        verifyNoMoreInteractions(cache);   // 第二删此刻还没跑

        second.getValue().run();           // Δ 后调度器执行
        verify(cache, times(2)).evict(1L);
    }
}
