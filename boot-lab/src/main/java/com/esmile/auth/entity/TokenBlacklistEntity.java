package com.esmile.auth.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * jti 级黑名单（jwt.md §3.3）：登出吊销与 RT 已用登记共用一张表。
 * 主键 = jti + "#" + kind —— 同一个 RT 在 logout 时同时写 REVOKED 与 USED_REFRESH 两行。
 */
@Getter
@NoArgsConstructor
@Entity
@Table(name = "token_blacklist")
public class TokenBlacklistEntity {

    public static final String KIND_REVOKED = "REVOKED";
    public static final String KIND_USED_REFRESH = "USED_REFRESH";

    @Id
    @Column(length = 64)
    private String id;

    /** token 自然过期时刻：读时忽略已过期的行，定时任务再物理清理。 */
    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    public TokenBlacklistEntity(String jti, String kind, Instant expiresAt) {
        this.id = id(jti, kind);
        this.expiresAt = expiresAt;
    }

    public static String id(String jti, String kind) {
        return jti + "#" + kind;
    }
}
