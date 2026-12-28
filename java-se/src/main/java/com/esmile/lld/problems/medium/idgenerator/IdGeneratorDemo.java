package com.esmile.lld.problems.medium.idgenerator;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * 实战 2 · 唯一 ID 生成器 ⭐ —— 契约式练习骨架（LLD = Low-Level Design，低阶设计）
 *
 * <p>玩法：本文件是唯一验收标准——空壳已生成（签名即契约），方法体由你实现；辅助类/内部结构仍由你从零设计，让 Demo 编译通过且 main 全 PASS。
 *
 * <p>需求口径（每条都有 Demo 验收对应）：
 * <ol>
 *   <li>接口 {@link IdGenerator#nextId()} → long：全局唯一、趋势递增</li>
 *   <li>{@link AtomicIdGenerator}(start)：单机口径；并发取号不重不漏
 *       （Demo：8 线程 × 1000 齐放，无重复且总数不少）</li>
 *   <li>{@link SnowflakeIdGenerator}(machineId, clock)：位布局 1+41+10+12（见类 javadoc）；
 *       同毫秒序列 0 起递进、翻毫秒归 0；时钟回拨抛 {@link IllegalStateException}；
 *       时刻一律取注入 {@link Clock}（用系统 now 会被 S3/S5 的时间戳断言抓住）</li>
 *   <li>并发验收口径：CountDownLatch 齐放（同停车场 S8 模式）</li>
 * </ol>
 *
 * <p>护栏：固定 Clock 下，单毫秒并发取号总数别超 4096（12 位序列上限）——
 * 序列耗尽的实现会自旋等下一毫秒，时钟不走就挂死；压并发前先算账（Demo 用例已按 4000 ≤ 4096 设计）。
 *
 * <p>YAGNI（You Aren't Gonna Need It；Demo 不验收，实现者自行决定）：
 * UUID 对照（为什么不用：无序、128 位字符串，索引/存储不友好）、DB 号段模式、
 * 时钟回拨「自旋追平」变体（Demo 只验收抛异常口径）、machineId 的 ZK/DB 自动分配、跨机房。
 */
public class IdGeneratorDemo {

    private static final List<String> FAILS = new ArrayList<>();

    public static void main(String[] args) throws Exception {
        // 场景 1 · 单机自增：趋势递增
        AtomicIdGenerator ag = new AtomicIdGenerator(0);
        long a1 = ag.nextId(), a2 = ag.nextId(), a3 = ag.nextId();
        check("S1 自增趋势递增", a1 < a2 && a2 < a3);

        // 场景 2 · 单机自增：并发不重不漏（8 线程 × 1000）
        Set<Long> autoIds = raceCollect(8, 1000, ag::nextId);
        check("S2 自增并发不重不漏（8000）", autoIds.size() == 8000);

        // 场景 3 · 雪花结构：固定时钟，首位号三个字段都能拆出来
        TestClock clock = new TestClock(Instant.parse("2026-12-25T10:00:00Z"));
        SnowflakeIdGenerator sg = new SnowflakeIdGenerator(7, clock);
        long first = sg.nextId();
        long expectTs = clock.instant().toEpochMilli() - SnowflakeIdGenerator.EPOCH;
        check("S3 雪花结构拆解（ts/machine/seq=0）",
                tsOf(first) == expectTs && machineOf(first) == 7 && seqOf(first) == 0);

        // 场景 4 · 雪花同毫秒递进：序列 0,1,2，时间戳不变
        long s1 = sg.nextId(), s2 = sg.nextId(), s3 = sg.nextId();
        check("S4 同毫秒序列递进", seqOf(s1) == 1 && seqOf(s2) == 2 && seqOf(s3) == 3
                && tsOf(s1) == tsOf(s2) && tsOf(s2) == tsOf(s3));

        // 场景 5 · 翻毫秒：时间戳 +1、序列归 0
        clock.advance(Duration.ofMillis(1));
        long rolled = sg.nextId();
        check("S5 翻毫秒 ts+1 且 seq 归 0", tsOf(rolled) == tsOf(s3) + 1 && seqOf(rolled) == 0);

        // 场景 6 · 雪花并发唯一（8 线程 × 500 = 4000 ≤ 4096，固定时钟安全）
        SnowflakeIdGenerator pg = new SnowflakeIdGenerator(42, clock);
        Set<Long> snowIds = raceCollect(8, 500, pg::nextId);
        check("S6 雪花并发不重不漏（4000）", snowIds.size() == 4000);

        // 场景 7 · 时钟回拨：拒绝服务
        boolean rollbackRejected = false;
        try {
            clock.advance(Duration.ofSeconds(-5));
            pg.nextId();
        } catch (IllegalStateException e) {
            rollbackRejected = true;
        }
        check("S7 时钟回拨拒绝", rollbackRejected);

        System.out.println(FAILS.isEmpty() ? "ALL PASS" : "FAILURES: " + FAILS);
        System.exit(FAILS.isEmpty() ? 0 : 1);
    }

    /** 64 位布局拆解：ts = [62..22]，machine = [21..12]，seq = [11..0]。 */
    static long tsOf(long id) {
        return (id >>> 22) & ((1L << 41) - 1);
    }

    static long machineOf(long id) {
        return (id >>> 12) & ((1L << 10) - 1);
    }

    static long seqOf(long id) {
        return id & ((1L << 12) - 1);
    }

    /** 齐放取号：每线程私有桶收集，避免验收本身依赖共享容器。 */
    private static Set<Long> raceCollect(int threads, int perThread, Supplier<Long> gen)
            throws InterruptedException {
        CountDownLatch gate = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(threads);
        List<Set<Long>> buckets = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            Set<Long> bucket = new HashSet<>();
            buckets.add(bucket);
            new Thread(() -> {
                try {
                    gate.await();
                    for (int j = 0; j < perThread; j++) {
                        bucket.add(gen.get());
                    }
                } catch (InterruptedException ignored) {
                    // 演示线程不响应中断
                } finally {
                    done.countDown();
                }
            }).start();
        }
        gate.countDown();
        done.await(10, TimeUnit.SECONDS);
        Set<Long> all = new HashSet<>();
        buckets.forEach(all::addAll);
        return all;
    }

    private static void check(String name, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + name);
        if (!ok) {
            FAILS.add(name);
        }
    }

    /** 可拨时钟：时间戳可确定性构造（同 ParkingLotDemo 模式） */
    private static final class TestClock extends Clock {
        private Instant now;

        TestClock(Instant start) {
            this.now = start;
        }

        void advance(Duration d) {
            now = now.plus(d);
        }

        @Override
        public Instant instant() {
            return now;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }
    }
}
