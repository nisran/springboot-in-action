package com.esmile.lld.concurrency.sync;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.Semaphore;

/**
 * 生产者-消费者信号量版：两个 Semaphore 表达两个方向的配额——空位（许可生产）与已占（许可消费）。
 * <p>Semaphore 只管配额不管互斥，Deque 本体另由 synchronized 保护。
 * 本题考配额思维与次序：acquire 在放/取之前、release 在之后，颠倒即死锁或超容。
 */
public class PcSemaphore implements ProducerConsumerDemo.Pc {

    private final Deque<Integer> buf = new ArrayDeque<>();
    private final Semaphore freeSlots;   // 空位配额：生产者 acquire，消费者 release
    private final Semaphore filledSlots; // 已占配额：消费者 acquire，生产者 release

    public PcSemaphore(int capacity) {
        this.freeSlots = new Semaphore(capacity);
        this.filledSlots = new Semaphore(0);
    }

    @Override
    public void produce(int item) {
        try {
            freeSlots.acquire(); // P(空位)：满了挂起
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt(); // 恢复中断位再包运行时上抛，签名禁受检异常
            throw new RuntimeException(e);
        }
        synchronized (buf) {
            buf.addLast(item);
        }
        filledSlots.release();   // V(已占)：叫醒等元素的消费者
    }

    @Override
    public int consume() {
        try {
            filledSlots.acquire(); // P(已占)：空了挂起
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException(e);
        }
        int item;
        synchronized (buf) {
            item = buf.pollFirst();
        }
        freeSlots.release();     // V(空位)：叫醒等空位的生产者
        return item;
    }
}
