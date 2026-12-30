package com.esmile.lld.problems.medium.digitalwallet;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 实战 18 · 数字钱包 Digital Wallet —— 契约式练习骨架
 *
 * <p>考点：交易账本 · 并发扣款的余额校验原子性。契约锚定 {@code Wallet} 一个类型名。
 *
 * <p>需求口径：
 * <ol>
 *   <li>createAccount(initialCents) 返回账户 id；transfer(from, to, cents) 原子划转</li>
 *   <li>余额不足 / 自转 / 金额 ≤ 0 → 抛 {@link IllegalStateException}，两账户都不动</li>
 *   <li>statement(id) 返回该账户交易流水（每笔一行，含方向与金额）</li>
 *   <li>并发考点：余额校验与扣减必须原子——两笔并发各转 600 而余额 700，恰好一笔成功（总额守恒）</li>
 *   <li>金额一律 int 分；YAGNI 不做：汇率、冻结、对账单导出</li>
 * </ol>
 */
public class DigitalWalletDemo {

    private static final List<String> FAILS = new ArrayList<>();

    public static void main(String[] args) throws Exception {
        Wallet wallet = new Wallet();
        String a = wallet.createAccount(1000);
        String b = wallet.createAccount(0);
        String c = wallet.createAccount(0);

        wallet.transfer(a, b, 300);
        check("顺序划转", wallet.balance(a) == 700 && wallet.balance(b) == 300);
        check("流水 1 笔", wallet.statement(a).size() == 1);

        boolean insufficient = false;
        try {
            wallet.transfer(a, c, 5000);
        } catch (IllegalStateException e) {
            insufficient = true;
        }
        check("余额不足拒绝且不动账", insufficient && wallet.balance(a) == 700 && wallet.balance(c) == 0);

        boolean selfTransfer = false;
        try {
            wallet.transfer(a, a, 1);
        } catch (IllegalStateException e) {
            selfTransfer = true;
        }
        check("自转拒绝", selfTransfer);

        // 并发：余额 700，两笔并发各转 600 → 恰好一笔成功，总额守恒
        AtomicInteger success = new AtomicInteger();
        int racers = 2;
        CountDownLatch gate = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(racers);
        for (int i = 0; i < racers; i++) {
            String to = (i == 0) ? b : c;
            new Thread(() -> {
                try {
                    gate.await();
                    wallet.transfer(a, to, 600);
                    success.incrementAndGet();
                } catch (InterruptedException | IllegalStateException ignored) {
                    // 竞争失败的转账按预期抛出
                } finally {
                    done.countDown();
                }
            }).start();
        }
        gate.countDown();
        done.await(5, TimeUnit.SECONDS);
        check("并发只成一笔", success.get() == 1);
        int total = wallet.balance(a) + wallet.balance(b) + wallet.balance(c);
        check("总额守恒 1000", total == 1000);
        check("赢家账本扣 600", wallet.balance(a) == 100);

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
