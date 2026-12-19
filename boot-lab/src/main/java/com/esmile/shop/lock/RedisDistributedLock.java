package com.esmile.shop.lock;

import java.time.Duration;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

/**
 * @Description Redis 实现：SET NX EX 一条命令原子加锁（坑①）；解锁 Lua 三步原子，token 不匹配不删（坑②防误删）
 * @Date 12/19/2026
 * @Created by nisran
 */
@Slf4j
@Component
public class RedisDistributedLock implements DistributedLock {

    /** GET + 比对 + DEL 在 Redis 端一次执行——拆成两条命令时 check-then-delete 竞态会删掉后来者的锁 */
    private static final RedisScript<Long> UNLOCK_SCRIPT = RedisScript.of("""
            if redis.call('get', KEYS[1]) == ARGV[1] then
                return redis.call('del', KEYS[1])
            else
                return 0
            end""", Long.class);

    private final StringRedisTemplate redisTemplate;

    public RedisDistributedLock(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    @Override
    public boolean tryLock(String key, String token, Duration ttl) {
        // 不设过期 = 持有者崩溃即死锁，EX 必带（坑③）
        Boolean acquired = redisTemplate.opsForValue().setIfAbsent(key, token, ttl);
        boolean ok = Boolean.TRUE.equals(acquired);
        if (ok) {
            log.info("LOCK-ACQ {} ttl={}", key, ttl);
        }
        return ok;
    }

    @Override
    public void unlock(String key, String token) {
        Long released = redisTemplate.execute(UNLOCK_SCRIPT, List.of(key), token);
        if (released == null || released == 0) {
            log.warn("LOCK-SKIP {} 锁已过期或被接管，跳过 DEL（唯一 token 防误删生效）", key);
        } else {
            log.info("LOCK-REL {}", key);
        }
    }
}
