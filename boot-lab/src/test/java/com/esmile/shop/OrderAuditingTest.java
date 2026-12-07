package com.esmile.shop;

import com.esmile.shop.entity.OrderEntity;
import com.esmile.shop.enums.OrderStatus;
import com.esmile.shop.repository.OrderRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * @Classname OrderAuditingTest
 * @Description Auditing 四注解：insert 填满四件套；update 只动 lastModified*，created* 不变
 * @Date 12/7/2026
 * @Created by nisran
 */
@SpringBootTest
class OrderAuditingTest {

    @Autowired
    private OrderRepository orderRepository;

    private final List<Long> createdIds = new ArrayList<>();

    private OrderEntity newOrder() {
        OrderEntity saved = orderRepository.save(new OrderEntity(
                1L, 1L, "audit-prod", 1, new BigDecimal("1.00")));
        createdIds.add(saved.getId());
        return saved;
    }

    @AfterEach
    void cleanUp() {
        orderRepository.deleteAllById(createdIds);
    }

    @Test
    void insertFillsAllFourAuditFields() {
        OrderEntity afterInsert = orderRepository.findById(newOrder().getId()).orElseThrow();

        assertThat(afterInsert.getCreatedAt()).isNotNull();
        assertThat(afterInsert.getCreatedBy()).isEqualTo("system");
        assertThat(afterInsert.getLastModifiedAt()).isNotNull();
        assertThat(afterInsert.getLastModifiedBy()).isEqualTo("system");
    }

    @Test
    void updateTouchesLastModifiedOnly() {
        OrderEntity saved = newOrder();
        LocalDateTime createdAt = orderRepository.findById(saved.getId()).orElseThrow().getCreatedAt();

        saved.setStatus(OrderStatus.PAID);
        orderRepository.save(saved);

        OrderEntity afterUpdate = orderRepository.findById(saved.getId()).orElseThrow();
        assertThat(afterUpdate.getStatus()).isEqualTo(OrderStatus.PAID);
        assertThat(afterUpdate.getCreatedAt()).isEqualTo(createdAt);           // created* 不被 update 覆写
        assertThat(afterUpdate.getLastModifiedAt()).isAfterOrEqualTo(createdAt);
        assertThat(afterUpdate.getLastModifiedBy()).isEqualTo("system");
    }
}
