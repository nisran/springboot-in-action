package com.esmile.auth.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.esmile.auth.entity.TokenBlacklistEntity;
import com.esmile.auth.repository.TokenBlacklistRepository;
import com.esmile.shop.entity.UserEntity;
import com.esmile.shop.enums.AppRole;
import com.esmile.shop.repository.UserRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * PG 黑名单（jwt.md §3.3）：惰性过期、双 kind 共存、链撤销、定时清理。
 */
@SpringBootTest
class PgTokenBlacklistTest {

    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");

    @Autowired
    private TokenBlacklistRepository blacklistRepository;
    @Autowired
    private UserRepository userRepository;

    private final MutableClock clock = new MutableClock(NOW);
    private final String jti = "jti-" + UUID.randomUUID();
    private PgTokenBlacklist blacklist;
    private Long createdUserId;

    @BeforeEach
    void setUp() {
        blacklist = new PgTokenBlacklist(blacklistRepository, userRepository, clock);
    }

    @AfterEach
    void cleanUp() {
        blacklistRepository.deleteAll();
        if (createdUserId != null) {
            userRepository.deleteById(createdUserId);
        }
    }

    @Test
    void revokedJtiLiveUntilExpiryThenIgnored() {
        blacklist.revoke(jti, NOW.plus(Duration.ofMinutes(30)));
        assertThat(blacklist.isRevoked(jti)).isTrue();

        clock.advance(Duration.ofMinutes(31));
        assertThat(blacklist.isRevoked(jti)).isFalse();
    }

    @Test
    void alreadyExpiredTokenIsNotRegistered() {
        blacklist.revoke(jti, NOW.minusSeconds(1));
        assertThat(blacklistRepository.existsById(
                TokenBlacklistEntity.id(jti, TokenBlacklistEntity.KIND_REVOKED))).isFalse();
    }

    @Test
    void usedRefreshLiveUntilExpiryThenIgnored() {
        blacklist.markRefreshUsed(jti, NOW.plus(Duration.ofDays(7)));
        assertThat(blacklist.isRefreshUsed(jti)).isTrue();

        clock.advance(Duration.ofDays(7).plusSeconds(1));
        assertThat(blacklist.isRefreshUsed(jti)).isFalse();
    }

    @Test
    void logoutWritesRevokedAndUsedRowsForSameJti() {
        Instant expiresAt = NOW.plus(Duration.ofDays(7));
        blacklist.revoke(jti, expiresAt);
        blacklist.markRefreshUsed(jti, expiresAt);

        assertThat(blacklist.isRevoked(jti)).isTrue();
        assertThat(blacklist.isRefreshUsed(jti)).isTrue();
        assertThat(blacklistRepository.count()).isEqualTo(2);
    }

    @Test
    void repeatedRevokeIsIdempotent() {
        Instant expiresAt = NOW.plus(Duration.ofMinutes(30));
        blacklist.revoke(jti, expiresAt);
        blacklist.revoke(jti, expiresAt);

        assertThat(blacklistRepository.count()).isEqualTo(1);
    }

    @Test
    void userCutoffRejectsOnlyEarlierTokens() {
        UserEntity user = userRepository.save(
                new UserEntity("bl-" + UUID.randomUUID(), "x", Set.of(AppRole.ROLE_USER), null, null));
        createdUserId = user.getId();
        String userId = String.valueOf(user.getId());

        blacklist.revokeUserFrom(userId, NOW);

        assertThat(blacklist.revokedBefore(userId, NOW.minusSeconds(60))).isTrue();
        assertThat(blacklist.revokedBefore(userId, NOW)).isFalse();          // 等于 cutoff 不撤销
        assertThat(blacklist.revokedBefore(userId, NOW.plusSeconds(60))).isFalse();
    }

    @Test
    void unknownUserHasNoCutoff() {
        assertThat(blacklist.revokedBefore("999999999", NOW.minusSeconds(60))).isFalse();
    }

    @Test
    void purgeRemovesOnlyExpiredRows() {
        blacklist.revoke(jti, NOW.plus(Duration.ofMinutes(30)));
        blacklistRepository.save(new TokenBlacklistEntity(
                "dead-" + UUID.randomUUID(), TokenBlacklistEntity.KIND_REVOKED, NOW.minusSeconds(1)));

        blacklist.purgeExpired();

        assertThat(blacklist.isRevoked(jti)).isTrue();
        assertThat(blacklistRepository.findAll())
                .allSatisfy(e -> assertThat(e.getExpiresAt()).isAfter(NOW));
    }

    /** 可变时钟：驱动「过期后惰性忽略」而不用 sleep。 */
    private static final class MutableClock extends Clock {
        private Instant instant;

        MutableClock(Instant instant) {
            this.instant = instant;
        }

        void advance(Duration duration) {
            instant = instant.plus(duration);
        }

        @Override
        public Instant instant() {
            return instant;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }
    }
}
