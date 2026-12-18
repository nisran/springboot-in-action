package com.esmile.auth.service;

import com.esmile.auth.config.JwtProperties;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.Ticker;
import java.time.Duration;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

/**
 * 黑名单读缓存（jwt.md §3.3）：Caffeine read-through 垫在 PG 前，真相永远在库里。
 * 写穿保证本实例即时生效。已知问题（2026-12-18 拍板不修，详见 jwt.md §3.3）：
 * put/invalidateAll 只生效于本实例，其他实例的旧值要等 TTL 才回源——窗口内刚吊销的
 * token 可能被放行、RT 复用检测可被绕过（跨实例并发 refresh 双双成功，链撤销不触发）。
 */
@Primary
@Component
public class CachedTokenBlacklist implements TokenBlacklistService {

    private static final int MAX_SIZE = 100_000;

    private final TokenBlacklistService delegate;
    private final Cache<String, Boolean> revokedCache;
    private final Cache<String, Boolean> usedRefreshCache;
    private final Cache<String, Boolean> cutoffCheckCache;

    @Autowired
    public CachedTokenBlacklist(PgTokenBlacklist delegate, JwtProperties props) {
        this(delegate, props.blacklistCacheTtl(), Ticker.systemTicker());
    }

    /** 测试注入假 Ticker 控制过期。 */
    CachedTokenBlacklist(TokenBlacklistService delegate, Duration ttl, Ticker ticker) {
        this.delegate = delegate;
        this.revokedCache = newCache(ttl, ticker);
        this.usedRefreshCache = newCache(ttl, ticker);
        this.cutoffCheckCache = newCache(ttl, ticker);
    }

    @Override
    public void revoke(String jti, Instant expiresAt) {
        delegate.revoke(jti, expiresAt);
        revokedCache.put(jti, true);          // 写穿：本实例下一次检查立刻命中
    }

    @Override
    public boolean isRevoked(String jti) {
        return revokedCache.get(jti, delegate::isRevoked);
    }

    @Override
    public void markRefreshUsed(String jti, Instant expiresAt) {
        delegate.markRefreshUsed(jti, expiresAt);
        usedRefreshCache.put(jti, true);
    }

    @Override
    public boolean isRefreshUsed(String jti) {
        return usedRefreshCache.get(jti, delegate::isRefreshUsed);
    }

    @Override
    public void revokeUserFrom(String userId, Instant cutoff) {
        delegate.revokeUserFrom(userId, cutoff);
        cutoffCheckCache.invalidateAll();     // 链撤销低频，整清最省事且不会漏
    }

    @Override
    public boolean revokedBefore(String userId, Instant issuedAt) {
        String key = userId + "@" + issuedAt.getEpochSecond();
        return cutoffCheckCache.get(key, k -> delegate.revokedBefore(userId, issuedAt));
    }

    private static Cache<String, Boolean> newCache(Duration ttl, Ticker ticker) {
        return Caffeine.newBuilder()
                .maximumSize(MAX_SIZE)
                .expireAfterWrite(ttl)
                .ticker(ticker)
                .build();
    }
}
