package com.esmile.auth.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.github.benmanes.caffeine.cache.Ticker;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class CaffeineTokenBlacklistTest {

    private final FakeTicker ticker = new FakeTicker();
    private final Instant now = Instant.parse("2026-01-01T00:00:00Z");
    private final CaffeineTokenBlacklist blacklist =
            new CaffeineTokenBlacklist(ticker, Clock.fixed(now, ZoneOffset.UTC));

    @Test
    void revokedJtiSurvivesUntilTokenExpiryThenEvicts() {
        blacklist.revoke("jti-1", now.plus(Duration.ofMinutes(30)));
        assertThat(blacklist.isRevoked("jti-1")).isTrue();

        ticker.advance(Duration.ofMinutes(31));
        assertThat(blacklist.isRevoked("jti-1")).isFalse();
    }

    @Test
    void alreadyExpiredTokenIsNotRegistered() {
        blacklist.revoke("old", now.minusSeconds(1));
        assertThat(blacklist.isRevoked("old")).isFalse();
    }

    @Test
    void usedRefreshSurvivesUntilTokenExpiryThenEvicts() {
        blacklist.markRefreshUsed("rt-1", now.plus(Duration.ofDays(7)));
        assertThat(blacklist.isRefreshUsed("rt-1")).isTrue();

        ticker.advance(Duration.ofDays(7).plusSeconds(1));
        assertThat(blacklist.isRefreshUsed("rt-1")).isFalse();
    }

    @Test
    void userCutoffRejectsOnlyEarlierTokensAndExpiresAfterEightDays() {
        blacklist.revokeUserFrom("u1", now);

        assertThat(blacklist.revokedBefore("u1", now.minusSeconds(60))).isTrue();
        assertThat(blacklist.revokedBefore("u1", now.plusSeconds(60))).isFalse();
        assertThat(blacklist.revokedBefore("someone-else", now.minusSeconds(60))).isFalse();

        ticker.advance(Duration.ofDays(8).plusSeconds(1));
        assertThat(blacklist.revokedBefore("u1", now.minusSeconds(60))).isFalse();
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
