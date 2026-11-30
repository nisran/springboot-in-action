package com.esmile.shop.repository;

import com.esmile.shop.entity.PointRecordEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/**
 * @Description 积分流水仓库
 * @Date 11/30/2026
 * @Created by nisran
 */
public interface PointRecordRepository extends JpaRepository<PointRecordEntity, Long> {

    boolean existsByOrderId(Long orderId);          // 幂等快路径（唯一键兜底）

    Optional<PointRecordEntity> findByOrderId(Long orderId);

    long countByUserId(Long userId);                // 测试断言：某用户是否产生过流水
}
