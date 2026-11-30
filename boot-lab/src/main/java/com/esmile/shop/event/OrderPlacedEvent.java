package com.esmile.shop.event;

/**
 * @Description 下单成功事件（事务内发布，AFTER_COMMIT 消费）
 * @Date 11/30/2026
 * @Created by nisran
 */
public record OrderPlacedEvent(Long orderId, Long userId, int points) {
}
