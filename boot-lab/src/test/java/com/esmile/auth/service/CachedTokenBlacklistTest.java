package com.esmile.auth.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.github.benmanes.caffeine.cache.Ticker;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

/**
 * 读缓存语义：TTL 内命中、过期回源、写穿即时、链撤销整清。
 */
class CachedTokenBlacklistTest {

    private static final Duration TTL = Duration.ofSeconds(5);
    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");

    private final FakeTicker ticker = new FakeTicker();
    private final StubBlacklist delegate = new StubBlacklist();
    private final CachedTokenBlacklist cache = new CachedTokenBlacklist(delegate, TTL, ticker);

    @Test
    void readsWithinTtlHitCache() {
        delegate.revoked = true;

        assertThat(cache.isRevoked("j1")).isTrue();
        assertThat(cache.isRevoked("j1")).isTrue();

        assertThat(delegate.isRevokedCalls).isEqualTo(1);
    }

    @Test
    void readAfterTtlFallsBackToDelegate() {
        delegate.revoked = true;
        cache.isRevoked("j1");

        ticker.advance(TTL.plusSeconds(1));
        cache.isRevoked("j1");

        assertThat(delegate.isRevokedCalls).isEqualTo(2);
    }

    @Test
    void revokeWritesThroughWithoutQueryingDelegate() {
        cache.revoke("j1", NOW.plusSeconds(1800));

        assertThat(cache.isRevoked("j1")).isTrue();
        assertThat(delegate.isRevokedCalls).isZero();
    }

    @Test
    void usedRefreshAlsoWritesThrough() {
        cache.markRefreshUsed("rt1", NOW.plusSeconds(3600));

        assertThat(cache.isRefreshUsed("rt1")).isTrue();
        assertThat(delegate.isRefreshUsedCalls).isZero();
    }

    @Test
    void readonlyNegativeResultIsCachedUntilTtl() {
        assertThat(cache.isRevoked("j1")).isFalse();
        delegate.revoked = true;                       // 别的实例刚登出，本实例缓存还没过期

        assertThat(cache.isRevoked("j1")).isFalse();   // 有界窗口：TTL 内仍读到旧值

        ticker.advance(TTL.plusSeconds(1));
        assertThat(cache.isRevoked("j1")).isTrue();    // 过期后回源
    }

    @Test
    void chainRevokeInvalidatesCutoffCacheImmediately() {
        delegate.cutoff = null;
        assertThat(cache.revokedBefore("u1", NOW)).isFalse();   // 负结果进缓存

        cache.revokeUserFrom("u1", NOW.plusSeconds(60));        // 写穿 + 整清

        assertThat(cache.revokedBefore("u1", NOW)).isTrue();    // 同实例立刻看到撤销
    }

    /** 记录调用次数的假实现。 */
    private static final class StubBlacklist implements TokenBlacklistService {
        boolean revoked;
        boolean refreshUsed;
        Instant cutoff;
        int isRevokedCalls;
        int isRefreshUsedCalls;
        int revokedBeforeCalls;

        @Override
        public void revoke(String jti, Instant expiresAt) {
            revoked = true;
        }

        @Override
        public boolean isRevoked(String jti) {
            isRevokedCalls++;
            return revoked;
        }

        @Override
        public void markRefreshUsed(String jti, Instant expiresAt) {
            refreshUsed = true;
        }

        @Override
        public boolean isRefreshUsed(String jti) {
            isRefreshUsedCalls++;
            return refreshUsed;
        }

        @Override
        public void revokeUserFrom(String userId, Instant cutoff) {
            this.cutoff = cutoff;
        }

        @Override
        public boolean revokedBefore(String userId, Instant issuedAt) {
            revokedBeforeCalls++;
            return cutoff != null && issuedAt.isBefore(cutoff);
        }
    }

    private static final class FakeTicker implements Ticker {
        private long nanos;

        @Override
        public long read() {
            return nanos;
        }

        void advance(Duration duration) {
            nanos += duration.toNanos();
        }
    }
}
