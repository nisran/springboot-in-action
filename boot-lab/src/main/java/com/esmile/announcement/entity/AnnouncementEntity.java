package com.esmile.announcement.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

/**
 * @Description 公告实体（Cache-Aside 教学载体：读多写少，redis.md §6）
 * @Date 12/18/2026
 * @Created by nisran
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "announcements")
@EntityListeners(AuditingEntityListener.class)
public class AnnouncementEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** unique 只为种子幂等判断（同 products.name） */
    @Column(unique = true, nullable = false, length = 200)
    private String title;

    @Column(nullable = false, columnDefinition = "text")
    private String content;

    @Column(nullable = false)
    private boolean enabled;

    @CreatedDate
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    /** insert/update 都填；列可空，真库 ALTER ADD NOT NULL 会失败（同 OrderEntity 口径） */
    @LastModifiedDate
    private LocalDateTime updatedAt;

    public AnnouncementEntity(String title, String content, boolean enabled) {
        this.title = title;
        this.content = content;
        this.enabled = enabled;
    }
}
