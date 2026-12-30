package com.esmile.lld.concurrency.design;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

/**
 * 并发篇 · 设计题 2 线程安全限流器（LLD 变体 → boot-lab AOP 限流切面同款思路）—— 契约式练习骨架
 * 题解锚点 docs/interview/02-concurrency/13-并发设计题.html #ratelimit
 *
 * <p>考点：窗口计数原子性 + 时间注入（Clock 可测）。契约锚定 {@code RateLimiter} 一个类型名，
 * 空壳已生成（签名即契约），方法体由你实现；辅助类/内部结构仍由你从零设计；口径定死「固定窗口计数」，滑动窗口版自选（题解另有时间戳滑动版）。
 *
 * <p>需求口径（每条都有 Demo 验收对应）：
 * <ol>
 *   <li>构造：{@code new RateLimiter(int maxPerWindow, long windowMillis, Clock clock)}，三参数构造时定死</li>
 *   <li>allow()：放行返回 true、拒绝返回 false；固定窗口按 windowMillis 切窗，窗内已放行计数
 *       &lt; maxPerWindow 才放行并计数 +1（Demo：前 3 个放行、第 4 个被拒）</li>
 *   <li>窗口切换：Clock 跨入新窗的一刻计数清零，新窗立刻恢复满额配额；新窗同样限 maxPerWindow
 *       （Demo：跨 3 个窗口各验一轮）</li>
 *   <li>同窗中途拒绝后，Clock 未跨入新窗就一直拒（Demo：半窗处再验一次）</li>
 *   <li>线程模型：多线程并发正确，同步手段由实现者定——并发 allow 也不许放超
 *       （本 Demo 单线程验时间语义，并发面由实现自查）</li>
 * </ol>
 *
 * <p>YAGNI（Demo 不验收，实现者自行决定）：maxPerWindow / windowMillis ≤ 0 校验、clock 为 null、
 * 按调用方限流、突发令牌桶、窗口起点对齐口径（首访对齐或纪元对齐均可，Demo 两种口径都过）。
 */
public class RateLimiterDemo {

    private static final List<String> FAILS = new ArrayList<>();

    static final class TestClock extends Clock {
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

    public static void main(String[] args) {
        TestClock clock = new TestClock(Instant.parse("2026-12-25T10:00:00Z"));
        RateLimiter limiter = new RateLimiter(3, 1000, clock);

        check("窗口内前 3 个放行", limiter.allow() && limiter.allow() && limiter.allow());
        check("第 4 个被拒", !limiter.allow());

        clock.advance(Duration.ofMillis(1000));
        check("新窗口配额重置", limiter.allow() && limiter.allow() && limiter.allow());
        check("新窗口同样限 3", !limiter.allow());

        clock.advance(Duration.ofMillis(500));
        check("同窗中途仍拒绝", !limiter.allow());

        clock.advance(Duration.ofMillis(500));
        check("再进新窗口恢复", limiter.allow());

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
