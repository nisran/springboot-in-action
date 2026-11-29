package com.esmile.shop;

import com.esmile.shop.entity.ProductEntity;
import com.esmile.shop.exception.BizException;
import com.esmile.shop.model.OrderVO;
import com.esmile.shop.repository.ProductRepository;
import com.esmile.shop.repository.UserRepository;
import com.esmile.shop.service.OrderService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * @Classname OrderServiceTest
 * @Description 下单主链路：扣库存 / 库存不足回滚 / 用户不存在
 * @Date 11/28/2026
 * @Created by nisran
 */
@SpringBootTest
class OrderServiceTest {

    @Autowired
    private OrderService orderService;
    @Autowired
    private ProductRepository productRepository;
    @Autowired
    private UserRepository userRepository;

    private ProductEntity newProduct(int stock) {
        return productRepository.save(new ProductEntity(
                "test-prod-" + UUID.randomUUID(), new BigDecimal("10.00"), stock));
    }

    private Long userId() {
        return userRepository.findByUsername("user").orElseThrow().getId();
    }

    @Test
    void placeOrderDeductsStock() {
        ProductEntity product = newProduct(10);

        OrderVO vo = orderService.placeOrder(userId(), product.getId(), 3);

        assertThat(vo.productName()).isEqualTo(product.getName());
        assertThat(vo.totalAmount()).isEqualByComparingTo(new BigDecimal("30.00"));
        assertThat(vo.status()).isEqualTo(com.esmile.shop.enums.OrderStatus.CREATED);
        assertThat(productRepository.findById(product.getId()).orElseThrow().getStock()).isEqualTo(7);
    }

    @Test
    void insufficientStockThrowsAndKeepsStock() {
        ProductEntity product = newProduct(5);

        BizException e = assertThrows(BizException.class,
                () -> orderService.placeOrder(userId(), product.getId(), 99));

        assertThat(e.getCode()).isEqualTo("OUT_OF_STOCK");
        // 事务回滚：库存必须原封不动（03 事务章深挖回滚规则）
        assertThat(productRepository.findById(product.getId()).orElseThrow().getStock()).isEqualTo(5);
    }

    @Test
    void userNotFoundThrows() {
        ProductEntity product = newProduct(10);

        BizException e = assertThrows(BizException.class,
                () -> orderService.placeOrder(999_999L, product.getId(), 1));

        assertThat(e.getCode()).isEqualTo("USER_NOT_FOUND");
    }
}
