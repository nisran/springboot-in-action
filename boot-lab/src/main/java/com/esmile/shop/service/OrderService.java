package com.esmile.shop.service;

import com.esmile.shop.model.OrderVO;

/**
 * @Description 下单服务接口（实现见 service.impl；事务行为在实现类上，接口只定契约）
 * @Date 11/29/2026
 * @Created by nisran
 */
public interface OrderService {

    OrderVO placeOrder(Long userId, Long productId, int quantity);
}
