package com.esmile.auth.service;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.Expiry;
import com.github.benmanes.caffeine.cache.Ticker;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.springframework.stereotype.Component;

/**
 * Caffeine 单机版黑名单（jwt.md §3.3）。
 * ①② 按 token 剩余寿命淘汰（不自建定时清理）；③ 固定 8 天（覆盖最长 7d 的 refresh）。
 */
@Component
public class CaffeineTokenBlacklist implements TokenBlacklistService {

    private static final Duration USER_CUTOFF_TTL = Duration.ofDays(8);
    private static final int MAX_SIZE = 100_000;

    private final Clock clock;
    private final Cache<String, Duration> revokedJti;
    private final Cache<String, Duration> usedRefresh;
    private final Cache<String, Instant> userCutoff;

    public CaffeineTokenBlacklist() {
        this(Ticker.systemTicker(), Clock.systemUTC());
    }

    /** 测试注入假时钟/假 Ticker，验证按剩余寿命淘汰。 */
    CaffeineTokenBlacklist(Ticker ticker, Clock clock) {
        this.clock = clock;
        this.revokedJti = expiringCache(ticker);
        this.usedRefresh = expiringCache(ticker);
        this.userCutoff = Caffeine.newBuilder()
                .maximumSize(MAX_SIZE)
                .expireAfterWrite(USER_CUTOFF_TTL)
                .ticker(ticker)
                .build();
    }

    @Override
    public void revoke(String jti, Instant expiresAt) {
        putUntil(revokedJti, jti, expiresAt);
    }

    @Override
    public boolean isRevoked(String jti) {
        return revokedJti.getIfPresent(jti) != null;
    }

    @Override
    public void markRefreshUsed(String jti, Instant expiresAt) {
        putUntil(usedRefresh, jti, expiresAt);
    }

    @Override
    public boolean isRefreshUsed(String jti) {
        return usedRefresh.getIfPresent(jti) != null;
    }

    @Override
    public void revokeUserFrom(String userId, Instant cutoff) {
        userCutoff.put(userId, cutoff);
    }

    @Override
    public boolean revokedBefore(String userId, Instant issuedAt) {
        Instant cutoff = userCutoff.getIfPresent(userId);
        return cutoff != null && issuedAt.isBefore(cutoff);
    }

    private void putUntil(Cache<String, Duration> cache, String jti, Instant expiresAt) {
        Duration remaining = Duration.between(clock.instant(), expiresAt);
        if (remaining.isNegative() || remaining.isZero()) {
            return;   // 已过期：exp 自会拦截，登记无意义
        }
        cache.put(jti, remaining);
    }

    private static Cache<String, Duration> expiringCache(Ticker ticker) {
        return Caffeine.newBuilder()
                .maximumSize(MAX_SIZE)
                .ticker(ticker)
                .expireAfter(new Expiry<String, Duration>() {
                    @Override
                    public long expireAfterCreate(String key, Duration remaining, long currentTime) {
                        return remaining.toNanos();
                    }

                    @Override
                    public long expireAfterUpdate(String key, Duration remaining,
                                                  long currentTime, long currentDuration) {
                        return currentDuration;
                    }

                    @Override
                    public long expireAfterRead(String key, Duration remaining,
                                                long currentTime, long currentDuration) {
                        return currentDuration;
                    }
                })
                .build();
    }
}
