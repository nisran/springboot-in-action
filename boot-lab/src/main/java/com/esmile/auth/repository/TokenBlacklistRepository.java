package com.esmile.auth.repository;

import com.esmile.auth.entity.TokenBlacklistEntity;
import java.time.Instant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.transaction.annotation.Transactional;

/**
 * token_blacklist 表访问（jwt.md §3.3）。
 */
public interface TokenBlacklistRepository extends JpaRepository<TokenBlacklistEntity, String> {

    /** 惰性过滤：过期行视为不存在（exp 已能拦截，过期登记无意义）。 */
    boolean existsByIdAndExpiresAtAfter(String id, Instant now);

    /** 派生删除要 select-then-remove，必须有事务；调度器调用无外层事务，声明在仓库层。 */
    @Transactional
    long deleteByExpiresAtBefore(Instant now);
}
