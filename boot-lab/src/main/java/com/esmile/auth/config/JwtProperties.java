package com.esmile.auth.config;

import java.time.Duration;
import java.util.Base64;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * jwt.* 配置；绑定即校验，坏配置直接拒绝启动（jwt.md §2.2）。
 * 这里只用 JDK Base64 做长度校验，jjwt 仍只被 TokenService 依赖。
 */
@ConfigurationProperties(prefix = "jwt")
public record JwtProperties(
        String secret,
        String issuer,
        Duration accessTokenTtl,
        Duration refreshTokenTtl,
        @DefaultValue("5s") Duration blacklistCacheTtl) {

    private static final int MIN_KEY_BYTES = 32; // HS256 要求 ≥256 bit

    public JwtProperties {
        requireText(secret, "jwt.secret");
        requireText(issuer, "jwt.issuer");
        requireTtl(accessTokenTtl, "jwt.access-token-ttl");
        requireTtl(refreshTokenTtl, "jwt.refresh-token-ttl");
        requireTtl(blacklistCacheTtl, "jwt.blacklist-cache-ttl");
        int keyBytes;
        try {
            keyBytes = Base64.getDecoder().decode(secret).length;
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("jwt.secret 必须是合法 Base64", e);
        }
        if (keyBytes < MIN_KEY_BYTES) {
            throw new IllegalArgumentException(
                    "jwt.secret 解码后 " + keyBytes + " 字节，HS256 要求 ≥" + MIN_KEY_BYTES + " 字节");
        }
    }

    private static void requireText(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " 不能为空");
        }
    }

    private static void requireTtl(Duration ttl, String name) {
        if (ttl == null || ttl.isZero() || ttl.isNegative()) {
            throw new IllegalArgumentException(name + " 必须为正时长");
        }
    }
}
