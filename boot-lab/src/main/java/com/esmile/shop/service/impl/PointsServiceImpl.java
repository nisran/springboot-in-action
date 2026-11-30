package com.esmile.shop.service.impl;

import com.esmile.shop.entity.PointRecordEntity;
import com.esmile.shop.enums.ErrorCode;
import com.esmile.shop.exception.BizException;
import com.esmile.shop.repository.PointRecordRepository;
import com.esmile.shop.repository.UserRepository;
import com.esmile.shop.service.PointsService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * @Description 积分发放：order_id 幂等 + 余额原子累加
 * @Date 11/30/2026
 * @Created by nisran
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PointsServiceImpl implements PointsService {

    private final PointRecordRepository pointRecordRepository;
    private final UserRepository userRepository;

    @Override
    @Transactional
    public void award(Long orderId, Long userId, int points) {
        if (pointRecordRepository.existsByOrderId(orderId)) {
            log.info("积分已发放，跳过 orderId={}", orderId);
            return;
        }

        pointRecordRepository.save(new PointRecordEntity(orderId, userId, points));

        // 原子累加：并发下单不会丢更新。注意不能用 clearAutomatically，
        // 否则会清掉同一事务里 product 的脏检查（库存更新丢失）。
        int updated = userRepository.incrementPoints(userId, points);
        if (updated == 0) {
            throw new BizException(ErrorCode.USER_NOT_FOUND, "用户不存在: id=" + userId, HttpStatus.NOT_FOUND);
        }

        log.info("积分发放 orderId={} userId={} points={}", orderId, userId, points);
    }
}
