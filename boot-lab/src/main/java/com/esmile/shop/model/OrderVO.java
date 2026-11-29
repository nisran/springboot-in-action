package com.esmile.shop.model;

import com.esmile.shop.enums.OrderStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * @Description 订单对外视图（record：不可变快照，天然匹配订单语义）
 * @Date 11/28/2026
 * @Created by nisran
 */
public record OrderVO(Long id,
                      String productName,
                      int quantity,
                      BigDecimal totalAmount,
                      OrderStatus status,
                      LocalDateTime createdAt) {
}
