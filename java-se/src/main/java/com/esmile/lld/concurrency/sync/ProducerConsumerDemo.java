package com.esmile.lld.concurrency.sync;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * 并发篇 · 同步题 7 生产者-消费者 ⭐（LLD 变体 → 日志异步落盘、任务队列）
 * 题解锚点 docs/interview/02-concurrency/12-经典同步题.html #p7
 *
 * <p>考点：快慢解耦三版对比——手写 wait/notify、库版 BlockingQueue、Semaphore 配额，
 * 同一契约三种实现。契约锚定三个实现类 {@code PcWaitNotify}（wait/notify 手写）·
 * {@code PcBlockingQueue}（内部必须用 java.util.concurrent.BlockingQueue——这版考的就是会用库）·
 * {@code PcSemaphore}（Semaphore 配额），三者均实现 Demo 内嵌接口 Pc
 * （{@code void produce(int)} / {@code int consume()}），空壳已生成（签名即契约），方法体由你实现；辅助类/内部结构仍由你从零设计。
 *
 * <p>需求口径（三版一致，每条都有 Demo 验收对应）：
 * <ol>
 *   <li>构造：{@code new XxxPc(int capacity)}，容量构造时定死，之后不可变、不扩容</li>
 *   <li>produce(int)：缓冲满则阻塞；consume()：缓冲空则阻塞，返回值即取到的元素；
 *       两签名不得抛受检异常（Demo 在 Runnable lambda 里调用）</li>
 *   <li>FIFO：先 produce 的先被 consume 到</li>
 *   <li>Demo 用同一套场景逐一验收三版：容量 5 灌 10 个、1 生产者 + 1 消费者
 *       （消费者线程先启动），5s 内跑完且收到的 0..9 与产出顺序精确相等</li>
 * </ol>
 *
 * <p>线程模型：多线程并发正确，同步手段由实现者定（synchronized/锁/CAS 均可，
 * PcBlockingQueue 例外——它的实现手段被类名定死）；验收只看按序收全与 5s 内跑完，
 * 不管线程调度顺序。
 *
 * <p>YAGNI（Demo 不验收，实现者自行决定）：多生产多消费者（并发版在 ds/无锁队列）、
 * 带超时版本、批量生产、关闭/终止语义。
 */
public class ProducerConsumerDemo {

    private static final List<String> FAILS = new ArrayList<>();

    interface Pc {
        void produce(int item) throws InterruptedException;

        int consume() throws InterruptedException;
    }

    public static void main(String[] args) throws Exception {
        runSuite("PcWaitNotify", new PcWaitNotify(5));
        runSuite("PcBlockingQueue", new PcBlockingQueue(5));
        runSuite("PcSemaphore", new PcSemaphore(5));

        System.out.println(FAILS.isEmpty() ? "ALL PASS" : "FAILURES: " + FAILS);
        System.exit(FAILS.isEmpty() ? 0 : 1);
    }

    private static void runSuite(String impl, Pc pc) throws Exception {
        int total = 10;
        List<Integer> received = new ArrayList<>();
        CountDownLatch done = new CountDownLatch(2);
        Thread consumer = new Thread(() -> {
            for (int i = 0; i < total; i++) {
                try {
                    received.add(pc.consume());
                } catch (InterruptedException e) {
                    throw new RuntimeException(e);
                }
            }
            done.countDown();
        });
        Thread producer = new Thread(() -> {
            for (int i = 0; i < total; i++) {
                try {
                    pc.produce(i);
                } catch (InterruptedException e) {
                    throw new RuntimeException(e);
                }
            }
            done.countDown();
        });
        consumer.start();
        producer.start();
        boolean finished = done.await(5, TimeUnit.SECONDS);
        List<Integer> expected = new ArrayList<>();
        for (int i = 0; i < total; i++) {
            expected.add(i);
        }
        check(impl + " 5s 内跑完且按序收全", finished && received.equals(expected));
    }

    private static void check(String name, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + name);
        if (!ok) {
            FAILS.add(name);
        }
    }
}
