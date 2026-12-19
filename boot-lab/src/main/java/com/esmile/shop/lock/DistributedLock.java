package com.esmile.shop.lock;

import java.time.Duration;

/**
 * @Description 分布式锁原语（redis.md §9）：加锁 SET NX EX 原子；解锁 Lua 比对 token 后 DEL，防误删他人锁
 * @Date 12/19/2026
 * @Created by nisran
 */
public interface DistributedLock {

    /** token 必须每次调用方新生成（唯一性由调用方保证），解锁时凭它确认锁还是自己的 */
    boolean tryLock(String key, String token, Duration ttl);

    /** token 不匹配时不删并 WARN——锁过期被接管是常态不是异常 */
    void unlock(String key, String token);
}
