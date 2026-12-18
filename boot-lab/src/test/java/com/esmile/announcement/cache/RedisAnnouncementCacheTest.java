package com.esmile.announcement.cache;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.esmile.announcement.entity.AnnouncementEntity;
import java.time.Duration;
import java.time.LocalDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

/**
 * @Classname RedisAnnouncementCacheTest
 * @Description Redis 原语：key/TTL/JSON 序列化往返（mock template，不碰真实 Redis——redis.md §4-1）
 * @Date 12/18/2026
 * @Created by nisran
 */
@ExtendWith(MockitoExtension.class)
class RedisAnnouncementCacheTest {

    @Mock
    private StringRedisTemplate redisTemplate;
    @Mock
    private ValueOperations<String, String> valueOps;

    /** Jackson 3（Boot 4 包名 tools.jackson）：官方推荐构造法；java.time 支持已内置，无需注册模块 */
    private final ObjectMapper objectMapper = JsonMapper.builder().build();
    private RedisAnnouncementCache cache;

    @BeforeEach
    void setUp() {
        cache = new RedisAnnouncementCache(redisTemplate, objectMapper, Duration.ofMinutes(30));
    }

    @Test
    void putWritesJsonWithTtl() {
        when(redisTemplate.opsForValue()).thenReturn(valueOps);

        cache.put(entity(1L, "维护公告", "停机维护", true));

        ArgumentCaptor<String> json = ArgumentCaptor.forClass(String.class);
        verify(valueOps).set(eq("announcement:1"), json.capture(), eq(Duration.ofMinutes(30)));
        assertThat(json.getValue()).contains("维护公告").contains("停机维护");
    }

    @Test
    void getHitDeserializes() throws Exception {
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        String json = objectMapper.writeValueAsString(entity(1L, "维护公告", "停机维护", true));
        when(valueOps.get("announcement:1")).thenReturn(json);

        AnnouncementEntity result = cache.get(1L);

        assertThat(result.getId()).isEqualTo(1L);
        assertThat(result.getTitle()).isEqualTo("维护公告");
        assertThat(result.isEnabled()).isTrue();
    }

    @Test
    void getMissReturnsNull() {
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        when(valueOps.get("announcement:1")).thenReturn(null);

        assertThat(cache.get(1L)).isNull();
    }

    @Test
    void evictDeletesKey() {
        cache.evict(1L);

        verify(redisTemplate).delete("announcement:1");
    }

    @Test
    void jsonRoundtripPreservesFields() throws Exception {
        AnnouncementEntity original = entity(1L, "维护公告", "停机维护", false);

        AnnouncementEntity back = objectMapper.readValue(
                objectMapper.writeValueAsString(original), AnnouncementEntity.class);

        assertThat(back.getId()).isEqualTo(1L);
        assertThat(back.getTitle()).isEqualTo("维护公告");
        assertThat(back.getContent()).isEqualTo("停机维护");
        assertThat(back.isEnabled()).isFalse();
        assertThat(back.getCreatedAt()).isEqualTo(original.getCreatedAt());
    }

    private AnnouncementEntity entity(Long id, String title, String content, boolean enabled) {
        AnnouncementEntity entity = new AnnouncementEntity(title, content, enabled);
        entity.setId(id);
        entity.setCreatedAt(LocalDateTime.parse("2026-12-18T10:00:00"));
        return entity;
    }
}
