package com.esmile.shop.entity;

import com.esmile.shop.enums.OrderStatus;
import com.esmile.shop.listener.OrderLifecycleListener;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;

/**
 * @Description 订单实体（快照列模式，不建实体关联）
 * @Date 11/28/2026
 * @Created by nisran
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "orders")
@EntityListeners({AuditingEntityListener.class, OrderLifecycleListener.class})
public class OrderEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long userId;

    @Column(nullable = false)
    private Long productId;

    /** 下单瞬间的商品名快照 */
    @Column(nullable = false)
    private String productName;

    @Column(nullable = false)
    private int quantity;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal totalAmount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OrderStatus status;

    @CreatedDate                              // auditing 接管（原手搓 now()）；insert 时填充
    @Column(nullable = false)
    private LocalDateTime createdAt;

    @CreatedBy                                // 无认证体系暂落 "system"，Security 进场后取当前人
    @Column(length = 64)
    private String createdBy;

    @LastModifiedDate                         // insert/update 都填；列可空，真库 ALTER ADD NOT NULL 会失败
    private LocalDateTime lastModifiedAt;

    @LastModifiedBy
    @Column(length = 64)
    private String lastModifiedBy;

    /** changelog 快照：@PostLoad 写、@PreUpdate diff 消费；@Transient 不入库也不参与 merge 拷贝 */
    @Transient
    private Map<String, String> snapshot;

    public OrderEntity(Long userId, Long productId, String productName, int quantity, BigDecimal totalAmount) {
        this.userId = userId;
        this.productId = productId;
        this.productName = productName;
        this.quantity = quantity;
        this.totalAmount = totalAmount;
        this.status = OrderStatus.CREATED;
    }
}
