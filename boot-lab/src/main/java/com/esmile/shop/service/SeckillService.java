package com.esmile.shop.service;

import com.esmile.shop.model.SeckillVO;

/**
 * @Description 秒杀演示场：分布式锁保护扣库存临界区（redis.md §9）
 * @Date 12/19/2026
 * @Created by nisran
 */
public interface SeckillService {

    /** delayMs = 教学旋钮：拖长临界区演示「业务超过 TTL」的双持锁，0~5000 */
    SeckillVO seckill(Long productId, long delayMs);
}
