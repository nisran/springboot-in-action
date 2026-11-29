package com.esmile.shop.repository;

import com.esmile.shop.entity.OrderEntity;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * @Description 订单仓库
 * @Date 11/28/2026
 * @Created by nisran
 */
public interface OrderRepository extends JpaRepository<OrderEntity, Long> {
}
