package com.esmile.shop.lock;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.data.redis.core.script.RedisScript;

/**
 * @Classname RedisDistributedLockTest
 * @Description 锁原语：SET NX EX 参数、Lua 解锁脚本、token 不匹配跳过（mock template，不碰真实 Redis——redis.md §4-1）
 * @Date 12/19/2026
 * @Created by nisran
 */
@ExtendWith(MockitoExtension.class)
class RedisDistributedLockTest {

    private static final String KEY = "lock:seckill:product:1";
    private static final String TOKEN = "token-abc";

    @Mock
    private StringRedisTemplate redisTemplate;
    @Mock
    private ValueOperations<String, String> valueOps;

    private RedisDistributedLock lock;

    @BeforeEach
    void setUp() {
        lock = new RedisDistributedLock(redisTemplate);
    }

    @Test
    void tryLockSetsKeyWithTokenAndTtl() {
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        when(valueOps.setIfAbsent(KEY, TOKEN, Duration.ofSeconds(3))).thenReturn(true);

        assertThat(lock.tryLock(KEY, TOKEN, Duration.ofSeconds(3))).isTrue();
    }

    @Test
    void tryLockReturnsFalseWhenKeyExists() {
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        when(valueOps.setIfAbsent(KEY, TOKEN, Duration.ofSeconds(3))).thenReturn(false);

        assertThat(lock.tryLock(KEY, TOKEN, Duration.ofSeconds(3))).isFalse();
    }

    @Test
    void tryLockTreatsNullAsFailure() {
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        when(valueOps.setIfAbsent(any(), any(), any(Duration.class))).thenReturn(null);

        assertThat(lock.tryLock(KEY, TOKEN, Duration.ofSeconds(3))).isFalse();
    }

    @Test
    void unlockExecutesLuaWithToken() {
        when(redisTemplate.execute(any(RedisScript.class), anyList(), eq(TOKEN))).thenReturn(1L);

        lock.unlock(KEY, TOKEN);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<RedisScript<String>> script = ArgumentCaptor.forClass(RedisScript.class);
        verify(redisTemplate).execute(script.capture(), eq(List.of(KEY)), eq(TOKEN));
        String lua = script.getValue().getScriptAsString();
        assertThat(lua).contains("get").contains("del").contains("KEYS[1]").contains("ARGV[1]");
    }

    @Test
    void unlockSwallowsNotOwnedResult() {
        when(redisTemplate.execute(any(RedisScript.class), anyList(), eq(TOKEN))).thenReturn(0L);

        lock.unlock(KEY, TOKEN);   // 锁已过期/被接管：只 WARN 不抛，调用方无感
    }
}
