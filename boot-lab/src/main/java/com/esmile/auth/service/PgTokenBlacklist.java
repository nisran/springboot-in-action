package com.esmile.auth.service;

import com.esmile.auth.entity.TokenBlacklistEntity;
import com.esmile.auth.repository.TokenBlacklistRepository;
import com.esmile.shop.repository.UserRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.concurrent.TimeUnit;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * PG 版黑名单（jwt.md §3.3；Q3 2026-12-08 修订取代 Caffeine）：重启不丢、多实例共享。
 * ①② 落 token_blacklist 表，读时忽略过期行 + 定时物理清理；③ 落 users.tokens_valid_after。
 */
@Component
public class PgTokenBlacklist implements TokenBlacklistService {

    private final TokenBlacklistRepository blacklistRepository;
    private final UserRepository userRepository;
    private final Clock clock;

    @Autowired
    public PgTokenBlacklist(TokenBlacklistRepository blacklistRepository,
                            UserRepository userRepository) {
        this(blacklistRepository, userRepository, Clock.systemUTC());
    }

    /** 测试注入固定/可变时钟。 */
    PgTokenBlacklist(TokenBlacklistRepository blacklistRepository,
                     UserRepository userRepository, Clock clock) {
        this.blacklistRepository = blacklistRepository;
        this.userRepository = userRepository;
        this.clock = clock;
    }

    @Override
    public void revoke(String jti, Instant expiresAt) {
        saveIfLive(TokenBlacklistEntity.KIND_REVOKED, jti, expiresAt);
    }

    @Override
    public boolean isRevoked(String jti) {
        return isLive(TokenBlacklistEntity.KIND_REVOKED, jti);
    }

    @Override
    public void markRefreshUsed(String jti, Instant expiresAt) {
        saveIfLive(TokenBlacklistEntity.KIND_USED_REFRESH, jti, expiresAt);
    }

    @Override
    public boolean isRefreshUsed(String jti) {
        return isLive(TokenBlacklistEntity.KIND_USED_REFRESH, jti);
    }

    @Override
    public void revokeUserFrom(String userId, Instant cutoff) {
        userRepository.updateTokensValidAfter(Long.parseLong(userId), cutoff);
    }

    @Override
    public boolean revokedBefore(String userId, Instant issuedAt) {
        return userRepository.findTokensValidAfterById(Long.parseLong(userId))
                .map(issuedAt::isBefore)   // 等于 cutoff 不算撤销（截秒语义）
                .orElse(false);
    }

    /** 过期行清理：正确性靠读时过滤，这里只防表膨胀（事务在仓库层）。 */
    @Scheduled(fixedDelay = 1, timeUnit = TimeUnit.HOURS)
    public void purgeExpired() {
        blacklistRepository.deleteByExpiresAtBefore(clock.instant());
    }

    private void saveIfLive(String kind, String jti, Instant expiresAt) {
        if (!expiresAt.isAfter(clock.instant())) {
            return;   // 已过期：exp 自会拦截，登记无意义
        }
        blacklistRepository.save(new TokenBlacklistEntity(jti, kind, expiresAt));
    }

    private boolean isLive(String kind, String jti) {
        return blacklistRepository.existsByIdAndExpiresAtAfter(
                TokenBlacklistEntity.id(jti, kind), clock.instant());
    }
}
