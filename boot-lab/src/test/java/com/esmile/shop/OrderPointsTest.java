package com.esmile.shop;

import com.esmile.shop.entity.PointRecordEntity;
import com.esmile.shop.entity.ProductEntity;
import com.esmile.shop.entity.UserEntity;
import com.esmile.shop.enums.AppRole;
import com.esmile.shop.exception.BizException;
import com.esmile.shop.model.OrderVO;
import com.esmile.shop.repository.PointRecordRepository;
import com.esmile.shop.repository.ProductRepository;
import com.esmile.shop.repository.UserRepository;
import com.esmile.shop.service.OrderService;
import com.esmile.shop.service.PointsService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * @Classname OrderPointsTest
 * @Description 积分：提交后异步加分 / 回滚不加 / 同单幂等
 * @Date 11/30/2026
 * @Created by nisran
 */
@SpringBootTest
class OrderPointsTest {

    @Autowired
    private OrderService orderService;
    @Autowired
    private PointsService pointsService;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private ProductRepository productRepository;
    @Autowired
    private PointRecordRepository pointRecordRepository;

    private UserEntity newUser() {
        return userRepository.save(new UserEntity(
                "points-user-" + UUID.randomUUID(), "x", Set.of(AppRole.ROLE_USER), null, null));
    }

    private ProductEntity newProduct(int stock) {
        return productRepository.save(new ProductEntity(
                "points-prod-" + UUID.randomUUID(), new BigDecimal("10.00"), stock));
    }

    private int pointsOf(Long userId) {
        return userRepository.findById(userId).orElseThrow().getPoints();
    }

    private void awaitPoints(Long userId, int expected) {
        long deadline = System.currentTimeMillis() + 2_000;
        while (System.currentTimeMillis() < deadline) {
            if (pointsOf(userId) == expected) {
                return;
            }
            try {
                Thread.sleep(20);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        fail("积分未在 2s 内达到 " + expected + "，当前=" + pointsOf(userId));
    }

    @Test
    void orderAwardsPointsAfterCommit() {
        UserEntity user = newUser();
        ProductEntity product = newProduct(10);

        OrderVO order = orderService.placeOrder(user.getId(), product.getId(), 3);

        awaitPoints(user.getId(), 30);
        assertThat(pointRecordRepository.findByOrderId(order.id()))
                .get()
                .extracting(PointRecordEntity::getPoints)
                .isEqualTo(30);
    }

    @Test
    void rollbackDoesNotAwardPoints() throws InterruptedException {
        UserEntity user = newUser();
        ProductEntity product = newProduct(5);

        assertThrows(BizException.class,
                () -> orderService.placeOrder(user.getId(), product.getId(), 99));

        // 负向断言：给可能的异步任务一个窗口，期间积分必须一直为 0
        for (int i = 0; i < 15; i++) {
            assertThat(pointsOf(user.getId())).isZero();
            assertThat(pointRecordRepository.countByUserId(user.getId())).isZero();
            Thread.sleep(20);
        }
    }

    @Test
    void awardIsIdempotentByOrderId() {
        UserEntity user = newUser();
        Long orderId = 9_000_000_000L + (long) (Math.random() * 1_000_000_000L);

        pointsService.award(orderId, user.getId(), 25);
        pointsService.award(orderId, user.getId(), 25);

        assertThat(pointsOf(user.getId())).isEqualTo(25);
        assertThat(pointRecordRepository.findByOrderId(orderId)).isPresent();
    }
}
