package com.esmile.lld.concurrency.sync;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * 并发篇 · 同步题 12 ABC 轮转（LLD 变体：顺序编排 → 状态机驱动）
 * 题解锚点 docs/interview/02-concurrency/12-经典同步题.html #p12
 *
 * <p>考点：FooBar 的 2 路推广到 3 路——k 线程按固定环形顺序严格轮转（共享序号 + 精确唤醒）。
 * 契约锚定 {@code AbcPrinter} 一个类型名，空壳已生成（签名即契约），方法体由你实现；辅助类/内部结构仍由你从零设计。
 *
 * <p>需求口径（每条都有 Demo 验收对应）：
 * <ol>
 *   <li>构造：{@code new AbcPrinter(int rounds)}，轮数构造时定死，之后不可变</li>
 *   <li>printA/printB/printC(Runnable) 各被一个线程调用一次，回调即「打印该字母」，
 *       方法内部负责时机编排——轮到谁才放行谁的回调；签名不得抛受检异常
 *       （Demo 在 Runnable lambda 里调用）</li>
 *   <li>输出序列定死：A→B→C 为一轮，严格循环 rounds 轮，Demo 验收
 *       {@code "ABC".repeat(rounds)} 精确相等</li>
 *   <li>三线程任意顺序启动都必须按上式输出（Demo 故意按 C→A→B 乱序启动）</li>
 *   <li>三个方法都在全部轮次输出完成后返回（Demo 用 CountDownLatch 收尾）</li>
 * </ol>
 *
 * <p>线程模型：多线程并发正确，同步手段由实现者定（synchronized/锁/CAS 均可）；
 * 验收只看最终拼接串与 5s 内跑完（无死锁），不管线程调度顺序。
 *
 * <p>YAGNI（Demo 不验收，实现者自行决定）：动态增减参与线程、字母表可配置、超时中断。
 */
public class AbcRotateDemo {

    private static final List<String> FAILS = new ArrayList<>();

    public static void main(String[] args) throws Exception {
        int rounds = 4;
        StringBuilder out = new StringBuilder();
        AbcPrinter printer = new AbcPrinter(rounds);
        CountDownLatch done = new CountDownLatch(3);

        // 故意按 C → A → B 乱序启动
        new Thread(() -> {
            printer.printC(() -> out.append("C"));
            done.countDown();
        }).start();
        new Thread(() -> {
            printer.printA(() -> out.append("A"));
            done.countDown();
        }).start();
        new Thread(() -> {
            printer.printB(() -> out.append("B"));
            done.countDown();
        }).start();

        check("5s 内跑完（无死锁）", done.await(5, TimeUnit.SECONDS));
        check("严格轮转 ABCABCABCABC", out.toString().equals("ABC".repeat(rounds)));

        System.out.println(FAILS.isEmpty() ? "ALL PASS" : "FAILURES: " + FAILS);
        System.exit(FAILS.isEmpty() ? 0 : 1);
    }

    private static void check(String name, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + name);
        if (!ok) {
            FAILS.add(name);
        }
    }
}
