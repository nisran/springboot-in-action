package com.esmile.auth.model;

import java.time.Instant;
import java.util.List;

/**
 * 解析后的 token 载荷（jwt.md §2）：Filter 据此构造 Authentication，
 * jti/expiresAt 供黑名单登记用。roles 只对 access token 有值。
 */
public record AccessClaims(
        String userId,
        String username,
        List<String> roles,
        String jti,
        Instant issuedAt,
        Instant expiresAt) {
}
