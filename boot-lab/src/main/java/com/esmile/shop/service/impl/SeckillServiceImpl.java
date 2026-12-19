package com.esmile.shop.service.impl;

import com.esmile.shop.entity.ProductEntity;
import com.esmile.shop.enums.ErrorCode;
import com.esmile.shop.exception.BizException;
import com.esmile.shop.lock.DistributedLock;
import com.esmile.shop.model.SeckillVO;
import com.esmile.shop.repository.ProductRepository;
import com.esmile.shop.service.SeckillService;
import java.time.Duration;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/**
 * @Description 编排：tryLock → 查/校验/扣库存 → finally unlock；抢锁失败 409 短路（不动 Redis）
 * @Date 12/19/2026
 * @Created by nisran
 */
@Service
public class SeckillServiceImpl implements SeckillService {

    static final long MAX_DELAY_MS = 5_000;

    private final DistributedLock lock;
    private final ProductRepository productRepository;
    private final Duration lockTtl;

    public SeckillServiceImpl(DistributedLock lock, ProductRepository productRepository,
                              @Value("${app.seckill.lock-ttl:3s}") Duration lockTtl) {
        this.lock = lock;
        this.productRepository = productRepository;
        this.lockTtl = lockTtl;
    }

    @Override
    public SeckillVO seckill(Long productId, long delayMs) {
        if (delayMs < 0 || delayMs > MAX_DELAY_MS) {
            throw new BizException(ErrorCode.INVALID_REQUEST,
                    "delayMs 取值 0~%d，当前=%d".formatted(MAX_DELAY_MS, delayMs), HttpStatus.BAD_REQUEST);
        }

        String key = "lock:seckill:product:" + productId;
        String token = UUID.randomUUID().toString();
        if (!lock.tryLock(key, token, lockTtl)) {
            throw new BizException(ErrorCode.LOCK_BUSY,
                    "同一商品的秒杀正在处理中，请稍后重试", HttpStatus.CONFLICT);
        }
        try {
            ProductEntity product = productRepository.findById(productId)
                    .orElseThrow(() -> new BizException(ErrorCode.PRODUCT_NOT_FOUND,
                            "商品不存在: id=" + productId, HttpStatus.NOT_FOUND));
            if (product.getStock() < 1) {
                throw new BizException(ErrorCode.OUT_OF_STOCK,
                        "库存不足: 剩余=" + product.getStock(), HttpStatus.BAD_REQUEST);
            }

            Thread.sleep(delayMs);   // 教学旋钮：拖长临界区，TTL 小于它就出双持锁（redis.md §9 演示剧本）

            // 锁内单写者，读-改-存即可；@Version 乐观锁是 DB 层兜底（§9 分工：锁挡进程并发，DB 挡万一）
            product.setStock(product.getStock() - 1);
            productRepository.save(product);
            return new SeckillVO(productId, product.getStock());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("秒杀临界区被中断", e);
        } finally {
            lock.unlock(key, token);   // finally：业务抛异常也必须释放，且凭同一 token
        }
    }
}
