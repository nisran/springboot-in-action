package com.esmile.announcement.cache;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

/**
 * @Classname DelayedDoubleDeleteWiringTest
 * @Description 条件装配验证：double-delete 下策略与调度器都创建（aside 默认档由全量回归覆盖）
 * @Date 12/18/2026
 * @Created by nisran
 */
@SpringBootTest(properties = "app.announcement.write-strategy=double-delete")
class DelayedDoubleDeleteWiringTest {

    @Autowired
    private AnnouncementEvictStrategy strategy;
    @Autowired
    private ThreadPoolTaskScheduler announcementEvictScheduler;

    @Test
    void doubleDeleteBeansWired() {
        assertThat(strategy).isInstanceOf(DelayedDoubleEvictStrategy.class);
        assertThat(announcementEvictScheduler).isNotNull();
    }
}
