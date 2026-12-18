package com.esmile.announcement.cache;

import com.esmile.announcement.entity.AnnouncementEntity;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import java.time.Duration;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/**
 * @Description Redis 实现：key=announcement:{id}，value=JSON 字符串（redis.md §4-3：禁 JDK 序列化）
 * @Date 12/18/2026
 * @Created by nisran
 */
@Slf4j
@Component
public class RedisAnnouncementCache implements AnnouncementCache {

    static final String KEY_PREFIX = "announcement:";

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final Duration ttl;

    public RedisAnnouncementCache(StringRedisTemplate redisTemplate, ObjectMapper objectMapper,
                                  @Value("${app.announcement.cache-ttl:30m}") Duration ttl) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
        this.ttl = ttl;
    }

    @Override
    public AnnouncementEntity get(Long id) {
        String json = redisTemplate.opsForValue().get(key(id));
        if (json == null) {
            log.info("MISS  {}", key(id));
            return null;
        }
        log.info("HIT   {}", key(id));
        return readValue(json);
    }

    @Override
    public void put(AnnouncementEntity announcement) {
        redisTemplate.opsForValue().set(key(announcement.getId()), writeValue(announcement), ttl);
    }

    @Override
    public void evict(Long id) {
        redisTemplate.delete(key(id));
        log.info("EVICT {}", key(id));
    }

    private String key(Long id) {
        return KEY_PREFIX + id;
    }

    private String writeValue(AnnouncementEntity announcement) {
        try {
            return objectMapper.writeValueAsString(announcement);
        } catch (JacksonException e) {   // Jackson 3 起是 unchecked，捕获只为包上下文信息
            throw new IllegalStateException("公告序列化失败: id=" + announcement.getId(), e);
        }
    }

    private AnnouncementEntity readValue(String json) {
        try {
            return objectMapper.readValue(json, AnnouncementEntity.class);
        } catch (JacksonException e) {
            throw new IllegalStateException("公告反序列化失败", e);
        }
    }
}
