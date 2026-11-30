package com.esmile.shop.service;

/**
 * @Description 积分服务：发积分 = 记一条流水 + 加余额（同事务）
 * @Date 11/30/2026
 * @Created by nisran
 */
public interface PointsService {

    void award(Long orderId, Long userId, int points);
}
