package com.esmile.lld.concurrency.sync;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;

/**
 * 生产者-消费者库版：阻塞全部委托 {@link ArrayBlockingQueue} 的 put/take。
 * <p>本题考会选库与选动词：put/take 阻塞，add 满抛异常，offer/poll 不阻塞。
 * 内部即一把 ReentrantLock + notFull/notEmpty 两个 Condition——等价于 PcWaitNotify 手写的 wait/notify。
 */
public class PcBlockingQueue implements ProducerConsumerDemo.Pc {

    private final BlockingQueue<Integer> queue;

    public PcBlockingQueue(int capacity) {
        this.queue = new ArrayBlockingQueue<>(capacity);
    }

    @Override
    public void produce(int item) {
        try {
            queue.put(item);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt(); // 恢复中断位再包运行时上抛，签名禁受检异常
            throw new RuntimeException(e);
        }
    }

    @Override
    public int consume() {
        try {
            return queue.take();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException(e);
        }
    }
}
