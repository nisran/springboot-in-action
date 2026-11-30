package com.esmile.shop;

import com.esmile.shop.entity.PointRecordEntity;
import com.esmile.shop.entity.ProductEntity;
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
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * @Classname OrderPointsTest
 * @Description 积分：下单加分 / 回滚不加 / 同单幂等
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

    private ProductEntity newProduct(int stock) {
        return productRepository.save(new ProductEntity(
                "points-prod-" + UUID.randomUUID(), new BigDecimal("10.00"), stock));
    }

    private Long userId() {
        return userRepository.findByUsername("user").orElseThrow().getId();
    }

    private int pointsOf(Long userId) {
        return userRepository.findById(userId).orElseThrow().getPoints();
    }

    @Test
    void orderAwardsPoints() {
        ProductEntity product = newProduct(10);
        Long userId = userId();
        int before = pointsOf(userId);

        OrderVO order = orderService.placeOrder(userId, product.getId(), 3);

        assertThat(pointsOf(userId)).isEqualTo(before + 30);
        assertThat(pointRecordRepository.findByOrderId(order.id()))
                .get()
                .extracting(PointRecordEntity::getPoints)
                .isEqualTo(30);
    }

    @Test
    void rollbackDoesNotAwardPoints() {
        ProductEntity product = newProduct(5);
        Long userId = userId();
        int beforePoints = pointsOf(userId);
        long beforeRecords = pointRecordRepository.count();

        assertThrows(BizException.class,
                () -> orderService.placeOrder(userId, product.getId(), 99));

        assertThat(pointsOf(userId)).isEqualTo(beforePoints);
        assertThat(pointRecordRepository.count()).isEqualTo(beforeRecords);
    }

    @Test
    void awardIsIdempotentByOrderId() {
        Long userId = userId();
        Long orderId = 9_000_000_000L + (long) (Math.random() * 1_000_000_000L);
        int before = pointsOf(userId);

        pointsService.award(orderId, userId, 25);
        pointsService.award(orderId, userId, 25);

        assertThat(pointsOf(userId)).isEqualTo(before + 25);
        assertThat(pointRecordRepository.findByOrderId(orderId)).isPresent();
    }
}
