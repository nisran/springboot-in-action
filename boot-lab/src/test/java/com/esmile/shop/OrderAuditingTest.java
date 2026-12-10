package com.esmile.shop;

import com.esmile.auth.model.LoginUser;
import com.esmile.shop.entity.OrderEntity;
import com.esmile.shop.enums.AppRole;
import com.esmile.shop.enums.OrderStatus;
import com.esmile.shop.repository.OrderRepository;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.task.DelegatingSecurityContextAsyncTaskExecutor;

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
    @Autowired
    private DelegatingSecurityContextAsyncTaskExecutor pointsExecutor;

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

    @Test
    void authenticatedContextBecomesAuditor() {
        LoginUser user = LoginUser.of("5", "audit-user", null, true, Set.of(AppRole.ROLE_USER));
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities()));
        try {
            OrderEntity saved = newOrder();
            assertThat(saved.getCreatedBy()).isEqualTo("audit-user");
            assertThat(saved.getLastModifiedBy()).isEqualTo("audit-user");
        } finally {
            SecurityContextHolder.clearContext();   // 测试线程复用，必须清
        }
    }

    @Test
    void pointsExecutorPropagatesContextToAsyncAudit() throws Exception {
        LoginUser user = LoginUser.of("5", "async-user", null, true, Set.of(AppRole.ROLE_USER));
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities()));
        try {
            // 提交发生在测试线程（带上下文）→ pointsExecutor 传播到池线程 → 审计读到同一归属
            CompletableFuture<OrderEntity> future = CompletableFuture.supplyAsync(
                    this::newOrder, pointsExecutor);
            OrderEntity saved = future.get(5, TimeUnit.SECONDS);
            assertThat(saved.getCreatedBy()).isEqualTo("async-user");
        } finally {
            SecurityContextHolder.clearContext();
        }
    }
}
