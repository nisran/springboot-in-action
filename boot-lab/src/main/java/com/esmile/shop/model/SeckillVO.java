package com.esmile.shop.model;

/**
 * @Description 秒杀结果：扣减后剩余库存（redis.md §9 演示场）
 * @Date 12/19/2026
 * @Created by nisran
 */
public record SeckillVO(Long productId, int remainingStock) {
}
