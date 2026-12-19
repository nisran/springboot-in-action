package com.esmile.shop.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.esmile.shop.entity.ProductEntity;
import com.esmile.shop.exception.BizException;
import com.esmile.shop.lock.DistributedLock;
import com.esmile.shop.model.SeckillVO;
import com.esmile.shop.repository.ProductRepository;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * @Classname SeckillServiceImplTest
 * @Description 锁编排：抢锁失败 409 短路、finally 释放、同一 token 贯穿（mock 不碰 Redis/PG——redis.md §4-1）
 * @Date 12/19/2026
 * @Created by nisran
 */
@ExtendWith(MockitoExtension.class)
class SeckillServiceImplTest {

    private static final Long PRODUCT_ID = 1L;
    private static final String KEY = "lock:seckill:product:" + PRODUCT_ID;
    private static final Duration TTL = Duration.ofSeconds(3);

    @Mock
    private DistributedLock lock;
    @Mock
    private ProductRepository productRepository;

    private SeckillServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new SeckillServiceImpl(lock, productRepository, TTL);
    }

    @Test
    void lockBusyThrows409AndNeverTouchesUnlockOrRepo() {
        when(lock.tryLock(eq(KEY), anyString(), eq(TTL))).thenReturn(false);

        assertThatThrownBy(() -> service.seckill(PRODUCT_ID, 0))
                .isInstanceOfSatisfying(BizException.class, e -> {
                    assertThat(e.getCode()).isEqualTo("LOCK_BUSY");
                    assertThat(e.getStatus().value()).isEqualTo(409);
                });

        verify(lock, never()).unlock(anyString(), anyString());   // 没拿到锁绝不能去解锁
        verify(productRepository, never()).findById(any());
    }

    @Test
    void successDecrementsSavesUnlocksInOrderWithSameToken() {
        when(lock.tryLock(eq(KEY), anyString(), eq(TTL))).thenReturn(true);
        when(productRepository.findById(PRODUCT_ID)).thenReturn(Optional.of(product(5)));

        SeckillVO result = service.seckill(PRODUCT_ID, 0);

        assertThat(result.remainingStock()).isEqualTo(4);

        ArgumentCaptor<String> token = ArgumentCaptor.forClass(String.class);
        InOrder order = inOrder(lock, productRepository);
        order.verify(lock).tryLock(eq(KEY), token.capture(), eq(TTL));
        order.verify(productRepository).save(any(ProductEntity.class));
        order.verify(lock).unlock(eq(KEY), token.capture());
        assertThat(token.getAllValues().get(0)).isEqualTo(token.getAllValues().get(1));
    }

    @Test
    void unlockRunsInFinallyWhenBusinessThrows() {
        when(lock.tryLock(eq(KEY), anyString(), eq(TTL))).thenReturn(true);
        when(productRepository.findById(PRODUCT_ID)).thenReturn(Optional.of(product(0)));

        assertThatThrownBy(() -> service.seckill(PRODUCT_ID, 0))
                .isInstanceOfSatisfying(BizException.class, e ->
                        assertThat(e.getCode()).isEqualTo("OUT_OF_STOCK"));

        verify(lock).unlock(eq(KEY), anyString());   // 业务抛异常锁也必须释放（finally）
    }

    @Test
    void unlockRunsInFinallyWhenUnexpectedError() {
        when(lock.tryLock(eq(KEY), anyString(), eq(TTL))).thenReturn(true);
        when(productRepository.findById(PRODUCT_ID)).thenReturn(Optional.of(product(5)));
        when(productRepository.save(any(ProductEntity.class))).thenThrow(new RuntimeException("db down"));

        assertThatThrownBy(() -> service.seckill(PRODUCT_ID, 0))
                .isInstanceOf(RuntimeException.class);

        verify(lock).unlock(eq(KEY), anyString());
    }

    @Test
    void missingProductThrows404AndStillUnlocks() {
        when(lock.tryLock(eq(KEY), anyString(), eq(TTL))).thenReturn(true);
        when(productRepository.findById(PRODUCT_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.seckill(PRODUCT_ID, 0))
                .isInstanceOfSatisfying(BizException.class, e ->
                        assertThat(e.getStatus().value()).isEqualTo(404));

        verify(lock).unlock(eq(KEY), anyString());
    }

    @Test
    void invalidDelayRejectedBeforeEvenTryingLock() {
        assertThatThrownBy(() -> service.seckill(PRODUCT_ID, 6_000))
                .isInstanceOfSatisfying(BizException.class, e ->
                        assertThat(e.getCode()).isEqualTo("INVALID_REQUEST"));

        verify(lock, never()).tryLock(anyString(), anyString(), any(Duration.class));
    }

    private ProductEntity product(int stock) {
        ProductEntity entity = new ProductEntity("机械键盘K870", BigDecimal.valueOf(399), stock);
        entity.setId(PRODUCT_ID);
        return entity;
    }
}
