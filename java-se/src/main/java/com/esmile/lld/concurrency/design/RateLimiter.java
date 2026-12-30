package com.esmile.lld.concurrency.design;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.PriorityQueue;

/** 签名即契约：方法体由练习者实现；不要改签名，辅助类自己设计。 */
public class RateLimiter {
    private final int maxPerWindow;
    private final long windowMillis;
    private final PriorityQueue<Instant> queue;
    private Clock clock;

    public RateLimiter(int maxPerWindow, long windowMillis, Clock clock) {
        this.maxPerWindow = maxPerWindow;
        this.windowMillis = windowMillis;
        this.clock = clock;
        queue = new PriorityQueue<>(maxPerWindow);
    }

    public boolean allow() {
        if (queue.size() < maxPerWindow) {
            queue.offer(clock.instant());
            return true;
        }
        // queue is full, check the eldest time still between windowMillis
        if (windowMillis <= Duration.between(queue.peek(), clock.instant()).toMillis()) {
            queue.poll();
            queue.offer(clock.instant());
            return true;
        }
        return false;
    }
}
