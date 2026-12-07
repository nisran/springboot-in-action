package com.esmile.shop;

import com.esmile.shop.entity.OrderEntity;
import com.esmile.shop.enums.OrderStatus;
import com.esmile.shop.repository.OrderRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * @Classname PersistenceContextTest
 * @Description §04 持久化上下文四指纹（Identity Map / 脏检查 / 自动 flush / detach）+ 一级缓存扩展组（clear / 跨事务 / persist 入缓存 / JPQL 必打库）
 *              SQL 计数用 Hibernate Statistics（测试配置开 generate_statistics），比肉眼数日志硬
 * @Date 12/7/2026
 * @Created by nisran
 */
@SpringBootTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
class PersistenceContextTest {

    @Autowired
    private OrderRepository orderRepository;
    @Autowired
    private EntityManager em;                       // Repository 底下的真身，@PersistenceContext 注入事务域代理
    @Autowired
    private EntityManagerFactory emf;
    @Autowired
    private TransactionTemplate transactionTemplate;

    private final List<Long> createdIds = new ArrayList<>();

    private OrderEntity newOrder() {
        OrderEntity saved = orderRepository.save(new OrderEntity(
                1L, 1L, "pc-prod", 1, new BigDecimal("1.00")));
        createdIds.add(saved.getId());
        return saved;
    }

    private Statistics statistics() {
        return emf.unwrap(SessionFactory.class).getStatistics();
    }

    @AfterEach
    void cleanUp() {
        orderRepository.deleteAllById(createdIds);
    }

    @Test
    void sameTxTwoFindByIdHitsIdentityMap() {
        Long id = newOrder().getId();

        transactionTemplate.executeWithoutResult(tx -> {   // 同一事务 = 同一持久化上下文
            statistics().clear();
            OrderEntity first = orderRepository.findById(id).orElseThrow();
            OrderEntity second = orderRepository.findById(id).orElseThrow();

            assertThat(statistics().getPrepareStatementCount()).isEqualTo(1);   // 两条 findById 只发一条 select
            assertThat(first).isSameAs(second);                                 // Identity Map：同一个 Java 对象
        });
    }

    @Test
    void clearEmptiesPersistenceContext() {
        Long id = newOrder().getId();

        transactionTemplate.executeWithoutResult(tx -> {
            statistics().clear();
            OrderEntity first = orderRepository.findById(id).orElseThrow();
            em.clear();                                     // 主动清空一级缓存
            assertThat(em.contains(first)).isFalse();       // 缓存里的实体全部脱管

            OrderEntity second = orderRepository.findById(id).orElseThrow();
            assertThat(statistics().getPrepareStatementCount()).isEqualTo(2);   // 缓存没了，第二条 select 照发
            assertThat(first).isNotSameAs(second);                              // 各自实例化，不再是同一对象
        });
    }

    @Test
    void crossTxFindByIdHasNoSharedCache() {
        Long id = newOrder().getId();

        statistics().clear();
        OrderEntity first = orderRepository.findById(id).orElseThrow();   // 事务 A：repo 方法自带隐式事务
        OrderEntity second = orderRepository.findById(id).orElseThrow();  // 事务 B：PC 已随 A 关闭

        assertThat(statistics().getPrepareStatementCount()).isEqualTo(2);   // 两次各发各的 select
        assertThat(first).isNotSameAs(second);                              // 一级缓存跟事务走，不是全局缓存
    }

    @Test
    void persistPutsEntityIntoCacheNoSelectOnFind() {
        transactionTemplate.executeWithoutResult(tx -> {
            statistics().clear();
            OrderEntity fresh = new OrderEntity(1L, 1L, "pc-cache-prod", 1, new BigDecimal("1.00"));
            em.persist(fresh);                          // IDENTITY：insert 立即执行
            Long freshId = fresh.getId();
            createdIds.add(freshId);

            OrderEntity found = em.find(OrderEntity.class, freshId);    // 新实体已在 PC 里
            assertThat(found).isSameAs(fresh);                              // 命中缓存，同一对象
            assertThat(statistics().getPrepareStatementCount()).isEqualTo(1);   // 只有那条 insert，find 不发 select
        });
    }

    @Test
    void sameQueryTwiceHitsDbButKeepsIdentity() {
        Long id = newOrder().getId();

        transactionTemplate.executeWithoutResult(tx -> {
            statistics().clear();
            List<OrderEntity> first = em.createQuery(
                    "select o from OrderEntity o where o.id = :id", OrderEntity.class)
                    .setParameter("id", id).getResultList();
            List<OrderEntity> second = em.createQuery(
                    "select o from OrderEntity o where o.id = :id", OrderEntity.class)
                    .setParameter("id", id).getResultList();

            assertThat(statistics().getQueryExecutionCount()).isEqualTo(2);     // JPQL 不走一级缓存，次次打库
            assertThat(statistics().getPrepareStatementCount()).isEqualTo(2);
            assertThat(first.get(0)).isSameAs(second.get(0));                   // 但 Identity Map 仍把两行装配成同一对象
        });
    }

    @Test
    void dirtyCheckWritesUpdateWithoutSave() {
        Long id = newOrder().getId();

        Statistics stats = statistics();
        stats.clear();
        transactionTemplate.executeWithoutResult(tx -> {
            OrderEntity order = orderRepository.findById(id).orElseThrow();
            order.setStatus(OrderStatus.PAID);          // 没有 save——update 是提交时脏检查自动生成的
        });
        printStats(stats);
        assertThat(stats.getEntityUpdateCount()).isEqualTo(1);   // 没 save，update 全靠脏检查

        OrderEntity after = orderRepository.findById(id).orElseThrow();     // 新事务读库验证
        assertThat(after.getStatus()).isEqualTo(OrderStatus.PAID);
    }

    @Test
    void queryAutoFlushesPendingChanges() {
        Long id = newOrder().getId();

        Statistics stats = statistics();
        stats.clear();
        transactionTemplate.executeWithoutResult(tx -> {
            OrderEntity order = orderRepository.findById(id).orElseThrow();
            order.setStatus(OrderStatus.PAID);          // 不 save

            // EM 直接发 JPQL：flush mode AUTO 会在查询前把脏变更刷成 SQL
            List<OrderEntity> hits = em.createQuery(
                            "select o from OrderEntity o where o.status = :status", OrderEntity.class)
                    .setParameter("status", OrderStatus.PAID)
                    .getResultList();

            printStats(stats);
            assertThat(stats.getEntityUpdateCount()).isEqualTo(1);   // flush 自动 update
            assertThat(stats.getQueryExecutionCount()).isEqualTo(1); // JPQL 本身一次
            assertThat(hits).extracting(OrderEntity::getId).containsExactly(id);
        });
    }

    @Test
    void detachedEntityChangeIsIgnored() {
        Long id = newOrder().getId();

        Statistics stats = statistics();
        stats.clear();
        transactionTemplate.executeWithoutResult(tx -> {
            OrderEntity order = orderRepository.findById(id).orElseThrow();
            em.detach(order);                           // 事务边界 = 持久化上下文生命周期：脱管即失联
            assertThat(em.contains(order)).isFalse();

            order.setStatus(OrderStatus.PAID);          // 改了也白改
        });
        printStats(stats);
        assertThat(stats.getEntityUpdateCount()).isZero();                  // update 一条不发
        assertThat(stats.getPrepareStatementCount()).isEqualTo(1);          // 只有那条 select

        OrderEntity after = orderRepository.findById(id).orElseThrow();
        assertThat(after.getStatus()).isEqualTo(OrderStatus.CREATED);       // 库里没变
    }

    /** 打全量计数器：裸语句数与预期差一时看这里（jpa-lab 记录用） */
    private void printStats(Statistics stats) {
        System.out.printf("[指纹] prepare=%d insert=%d update=%d delete=%d load=%d query=%d flush=%d connect=%d%n",
                stats.getPrepareStatementCount(), stats.getEntityInsertCount(), stats.getEntityUpdateCount(),
                stats.getEntityDeleteCount(), stats.getEntityLoadCount(), stats.getQueryExecutionCount(),
                stats.getFlushCount(), stats.getConnectCount());
    }
}
