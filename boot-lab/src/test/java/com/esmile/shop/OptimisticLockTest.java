package com.esmile.shop;

import com.esmile.shop.entity.ProductEntity;
import com.esmile.shop.repository.ProductRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * @Classname OptimisticLockTest
 * @Description §06 @Version 乐观锁：丢更新兜底 / 版本自增 / 失败重试 / 批量 JPQL 绕过版本 / 悲观锁 select for update 对位
 * @Date 12/7/2026
 * @Created by nisran
 */
@SpringBootTest(properties = "logging.level.org.hibernate.SQL=DEBUG")
@ExtendWith(OutputCaptureExtension.class)
class OptimisticLockTest {

    @Autowired
    private ProductRepository productRepository;
    @Autowired
    private EntityManager em;
    @Autowired
    private TransactionTemplate transactionTemplate;

    private ProductEntity newProduct(int stock) {
        return productRepository.save(new ProductEntity(
                "lock-prod-" + UUID.randomUUID(), new BigDecimal("10.00"), stock));
    }

    @Test
    void staleSecondCommitThrowsOptimisticLockFailure() {
        ProductEntity p = newProduct(10);
        ProductEntity copyA = productRepository.findById(p.getId()).orElseThrow();   // 两个事务各读一份
        ProductEntity copyB = productRepository.findById(p.getId()).orElseThrow();   // （隐式事务，互不共享缓存）

        copyA.setStock(copyA.getStock() - 1);
        productRepository.save(copyA);                       // 先提交：version 0→1，成功

        copyB.setStock(copyB.getStock() - 1);                // 后提交：还拿着 version=0
        assertThrows(ObjectOptimisticLockingFailureException.class,
                () -> productRepository.save(copyB));        // update where version=0 命中 0 行 → 乐观锁异常
    }

    @Test
    void retryAfterReloadLandsBothDeductions() {
        ProductEntity p = newProduct(10);
        ProductEntity copyA = productRepository.findById(p.getId()).orElseThrow();
        ProductEntity copyB = productRepository.findById(p.getId()).orElseThrow();

        copyA.setStock(copyA.getStock() - 1);
        productRepository.save(copyA);

        copyB.setStock(copyB.getStock() - 1);
        try {
            productRepository.save(copyB);
        } catch (ObjectOptimisticLockingFailureException e) {
            // 笔记口径：失败方捕获异常 → 重查最新版本再改（也可提示重试）
            ProductEntity fresh = productRepository.findById(p.getId()).orElseThrow();
            fresh.setStock(fresh.getStock() - 1);
            productRepository.save(fresh);
        }

        ProductEntity after = productRepository.findById(p.getId()).orElseThrow();
        assertThat(after.getStock()).isEqualTo(8);           // 无版本会丢更新变 9；版本+重试两笔都不丢
        assertThat(after.getVersion()).isEqualTo(2);
    }

    @Test
    void versionBumpsOnUpdate() {
        ProductEntity p = newProduct(10);
        assertThat(p.getVersion()).isZero();                 // 新实体版本 0

        p.setStock(9);
        productRepository.save(p);

        ProductEntity after = productRepository.findById(p.getId()).orElseThrow();
        assertThat(after.getVersion()).isEqualTo(1);         // 提交成功 version+1
    }

    @Test
    void bulkJpqlUpdateSkipsVersionCheck() {
        ProductEntity p = newProduct(10);

        transaction(() -> em.createQuery("update ProductEntity p set p.stock = p.stock - 1 where p.id = :id")
                .setParameter("id", p.getId())
                .executeUpdate());                           // 批量 JPQL 直达 SQL，绕过持久化上下文与版本比对

        ProductEntity after = productRepository.findById(p.getId()).orElseThrow();
        assertThat(after.getStock()).isEqualTo(9);           // 扣减生效
        assertThat(after.getVersion()).isZero();             // 版本纹丝没动——批量 SQL 不做乐观锁检查
    }

    @Test
    void pessimisticWriteLockAppendsForUpdate(CapturedOutput output) {
        ProductEntity p = newProduct(10);

        transaction(() -> em.find(ProductEntity.class, p.getId(), LockModeType.PESSIMISTIC_WRITE));
        // 悲观锁对位：select ... for update 显式提前锁行（冲突激烈的热点行用），锁随事务释放

        assertThat(output.getAll()).contains("for update");
    }

    private void transaction(Runnable work) {
        transactionTemplate.executeWithoutResult(tx -> work.run());
    }
}
