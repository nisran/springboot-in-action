package com.esmile.shop.entity;

import com.esmile.shop.enums.ChangelogType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * @Description 通用字段级变更账本：type+biz_id 定位到任意业务行；只追加不修改
 * @Date 12/7/2026
 * @Created by nisran
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "changelog",
       indexes = @Index(name = "idx_changelog_type_biz", columnList = "type, biz_id"))
public class ChangelogEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private ChangelogType type;

    /** 业务主键（orders.id / users.id ...），不建实体关联，快照风格 */
    @Column(name = "biz_id", nullable = false)
    private Long bizId;

    @Column(nullable = false, length = 64)
    private String field;

    @Column(length = 255)
    private String oldValue;

    @Column(length = 255)
    private String newValue;

    /** 与 Auditing 同源：AuditorAware 供人，无认证体系暂落 "system" */
    @Column(length = 64)
    private String changedBy;

    @Column(nullable = false)
    private LocalDateTime changedAt;

    public ChangelogEntity(ChangelogType type, Long bizId, String field, String oldValue, String newValue) {
        this.type = type;
        this.bizId = bizId;
        this.field = field;
        this.oldValue = oldValue;
        this.newValue = newValue;
        this.changedAt = LocalDateTime.now();
    }
}
