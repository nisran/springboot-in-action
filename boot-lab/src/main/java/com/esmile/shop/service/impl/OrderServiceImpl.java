package com.esmile.shop.service.impl;

import com.esmile.aop.annotation.Loggable;
import com.esmile.shop.entity.OrderEntity;
import com.esmile.shop.entity.ProductEntity;
import com.esmile.shop.enums.ErrorCode;
import com.esmile.shop.event.OrderPlacedEvent;
import com.esmile.shop.exception.BizException;
import com.esmile.shop.model.OrderVO;
import com.esmile.shop.repository.OrderRepository;
import com.esmile.shop.repository.ProductRepository;
import com.esmile.shop.repository.UserRepository;
import com.esmile.shop.service.OrderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * @Description 下单主链路：查用户→查商品→校验库存→扣库存→落订单
 * @Date 11/29/2026
 * @Created by nisran
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OrderServiceImpl implements OrderService {

    private final UserRepository userRepository;
    private final ProductRepository productRepository;
    private final OrderRepository orderRepository;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    @Loggable
    @Transactional(rollbackFor = Exception.class)
    public OrderVO placeOrder(Long userId, Long productId, int quantity) {
        userRepository.findById(userId)
                .orElseThrow(() -> new BizException(ErrorCode.USER_NOT_FOUND, "用户不存在: id=" + userId, HttpStatus.NOT_FOUND));

        ProductEntity product = productRepository.findById(productId)
                .orElseThrow(() -> new BizException(ErrorCode.PRODUCT_NOT_FOUND, "商品不存在: id=" + productId, HttpStatus.NOT_FOUND));

        if (product.getStock() < quantity) {
            throw new BizException(ErrorCode.OUT_OF_STOCK,
                    "库存不足: 剩余=%d, 需=%d".formatted(product.getStock(), quantity), HttpStatus.BAD_REQUEST);
        }

        product.setStock(product.getStock() - quantity);

        OrderEntity order = orderRepository.save(new OrderEntity(
                userId, productId, product.getName(), quantity,
                product.getPrice().multiply(BigDecimal.valueOf(quantity))));

        // 事务内发布；OrderPointsListener 在 AFTER_COMMIT 异步发放（回滚不触发）
        int points = order.getTotalAmount().setScale(0, RoundingMode.DOWN).intValue();
        eventPublisher.publishEvent(new OrderPlacedEvent(order.getId(), userId, points));

        log.info("下单成功 orderId={} productId={} 扣库存后剩余={} 积分={}（提交后异步发放）",
                order.getId(), productId, product.getStock(), points);
        return new OrderVO(order.getId(), order.getProductName(), order.getQuantity(),
                order.getTotalAmount(), order.getStatus(), order.getCreatedAt());
    }
}
