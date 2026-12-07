package com.esmile.shop;

import com.esmile.shop.entity.ChangelogEntity;
import com.esmile.shop.entity.OrderEntity;
import com.esmile.shop.enums.ChangelogType;
import com.esmile.shop.enums.OrderStatus;
import com.esmile.shop.repository.ChangelogRepository;
import com.esmile.shop.repository.OrderRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * @Classname OrderChangelogTest
 * @Description 字段级 changelog：@PreUpdate diff → 同事务落通用账本（type=ORDER）；回滚即不留痕
 * @Date 12/7/2026
 * @Created by nisran
 */
@SpringBootTest(properties = "logging.level.com.esmile.shop.listener=DEBUG")   // 七钩子指纹日志放出来看
class OrderChangelogTest {

    @Autowired
    private OrderRepository orderRepository;
    @Autowired
    private ChangelogRepository changelogRepository;
    @Autowired
    private TransactionTemplate transactionTemplate;

    private final List<Long> createdOrderIds = new ArrayList<>();

    private OrderEntity newOrder() {
        return orderRepository.save(new OrderEntity(
                1L, 1L, "changelog-prod", 1, new BigDecimal("1.00")));
    }

    @AfterEach
    void cleanUp() {
        changelogRepository.deleteAll();
        orderRepository.deleteAllById(createdOrderIds);
    }

    @Test
    void statusChangeWritesOneChangelogRow() {
        OrderEntity saved = newOrder();
        createdOrderIds.add(saved.getId());

        OrderEntity copy = orderRepository.findById(saved.getId()).orElseThrow();
        copy.setStatus(OrderStatus.PAID);
        orderRepository.save(copy);

        List<ChangelogEntity> rows = changelogRepository.findByTypeAndBizId(ChangelogType.ORDER, saved.getId());
        assertThat(rows).hasSize(1);
        ChangelogEntity row = rows.get(0);
        assertThat(row.getField()).isEqualTo("status");
        assertThat(row.getOldValue()).isEqualTo(OrderStatus.CREATED.name());
        assertThat(row.getNewValue()).isEqualTo(OrderStatus.PAID.name());
        assertThat(row.getChangedBy()).isEqualTo("system");   // AuditorAware 同源（块 C）
        assertThat(row.getChangedAt()).isNotNull();
    }

    @Test
    void multiFieldChangeWritesOneRowPerField() {
        OrderEntity saved = newOrder();
        createdOrderIds.add(saved.getId());

        OrderEntity copy = orderRepository.findById(saved.getId()).orElseThrow();
        copy.setStatus(OrderStatus.PAID);
        copy.setQuantity(3);
        orderRepository.save(copy);

        List<ChangelogEntity> rows = changelogRepository.findByTypeAndBizId(ChangelogType.ORDER, saved.getId());
        assertThat(rows).extracting(ChangelogEntity::getField)
                .containsExactlyInAnyOrder("status", "quantity");
    }

    @Test
    void insertWritesNoChangelog() {
        OrderEntity saved = newOrder();
        createdOrderIds.add(saved.getId());

        assertThat(changelogRepository.findByTypeAndBizId(ChangelogType.ORDER, saved.getId())).isEmpty();
    }

    @Test
    void deleteFiresHooksWithoutChangelog() {
        OrderEntity saved = newOrder();
        orderRepository.delete(saved);          // @PreRemove/@PostRemove 指纹日志见控制台

        assertThat(changelogRepository.findByTypeAndBizId(ChangelogType.ORDER, saved.getId())).isEmpty();
    }

    @Test
    void rollbackLeavesNoChangelog() {
        AtomicReference<Long> orderId = new AtomicReference<>();
        transactionTemplate.executeWithoutResult(status -> {
            OrderEntity saved = newOrder();
            orderId.set(saved.getId());
            saved.setStatus(OrderStatus.PAID);
            orderRepository.save(saved);
            status.setRollbackOnly();            // 整体回滚：orders 与 changelog 一起消失
        });

        assertThat(changelogRepository.findByTypeAndBizId(ChangelogType.ORDER, orderId.get())).isEmpty();
    }
}
