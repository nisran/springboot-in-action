package com.esmile.shop.entity;

import com.esmile.shop.enums.AppRole;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.ColumnDefault;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;

/**
 * @Description 用户实体
 * @Date 11/28/2026
 * @Created by nisran
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "users")                                   // jpa.md MUST 1：user 是 PG 保留字
public class UserEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)  // PG BIGSERIAL 自增
    private Long id;

    @Column(unique = true, nullable = false)
    private String username;

    @Column(nullable = false)
    private String password;                             // 只存 BCrypt 摘要（jpa.md MUST 4）

    private boolean enabled = true;

    @ElementCollection(fetch = FetchType.EAGER)          // jpa.md MUST 3：认证路径无事务，LAZY 会炸
    @CollectionTable(name = "user_roles",
                     joinColumns = @JoinColumn(name = "user_id"))
    @Column(name = "role")
    @Enumerated(EnumType.STRING)
    private Set<AppRole> roles = new HashSet<>();

    /** 手机号（脱敏素材，可空） */
    @Column(length = 11)
    private String phone;

    /** 身份证号（脱敏素材） */
    @Column(name = "id_card", length = 18)
    private String idCard;

    /** 积分余额（point_records 是账本，这里冗余便于查询） */
    @Column(nullable = false)
    @ColumnDefault("0")
    private int points;

    /** token 纪元：链撤销后 iat 早于该时刻的 token 全部拒绝（jwt.md §3.3）。 */
    @Column(name = "tokens_valid_after")
    private Instant tokensValidAfter;

    public UserEntity(String username, String password, Set<AppRole> roles, String phone, String idCard) {
        this.username = username;
        this.password = password;
        this.roles = roles;
        this.phone = phone;
        this.idCard = idCard;
    }
}
