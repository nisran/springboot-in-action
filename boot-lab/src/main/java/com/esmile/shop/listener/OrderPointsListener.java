package com.esmile.shop.listener;

import com.esmile.shop.event.OrderPlacedEvent;
import com.esmile.shop.service.PointsService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * @Description 订单提交后异步发积分：回滚不触发；失败不影响订单
 * @Date 11/30/2026
 * @Created by nisran
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OrderPointsListener {

    private final PointsService pointsService;

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onOrderPlaced(OrderPlacedEvent event) {
        log.info("订单已提交，异步发积分 orderId={} userId={} points={}",
                event.orderId(), event.userId(), event.points());
        pointsService.award(event.orderId(), event.userId(), event.points());
    }
}
