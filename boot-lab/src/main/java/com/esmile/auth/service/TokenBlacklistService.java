package com.esmile.auth.service;

import java.time.Instant;

/**
 * 黑名单接口（jwt.md §3.3）：三张表 —— 登出 jti、已用 refresh、用户级链撤销。
 * 本期 Caffeine 单机实现；多实例时新增 Redis 实现即可，调用方零改动。
 */
public interface TokenBlacklistService {

    /** ① 登出黑名单：条目活到 token 自然过期。 */
    void revoke(String jti, Instant expiresAt);

    boolean isRevoked(String jti);

    /** ② 已用 refresh 表：复用检测依据。 */
    void markRefreshUsed(String jti, Instant expiresAt);

    boolean isRefreshUsed(String jti);

    /** ③ 链撤销：cutoff 之后该用户 iat &lt; cutoff 的 token 全部拒绝。 */
    void revokeUserFrom(String userId, Instant cutoff);

    boolean revokedBefore(String userId, Instant issuedAt);
}
