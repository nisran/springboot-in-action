package com.esmile.lld.concurrency.sync;

import java.util.concurrent.ArrayBlockingQueue;

/** 签名即契约：方法体由练习者实现；不要改签名，辅助类自己设计。 */
public class PcWaitNotify implements ProducerConsumerDemo.Pc {

    private final ArrayBlockingQueue<Integer> buff;
    private final Integer capacity;

    public PcWaitNotify(int capacity) {
        this.buff = new ArrayBlockingQueue<>(capacity);
        this.capacity = capacity;
    }

    @Override
    public synchronized void produce(int item) {
       while (buff.size() >= capacity) {
           try {
               wait();
           } catch (InterruptedException e) {
               Thread.currentThread().interrupt(); // 恢复中断位再包运行时上抛，签名禁受检异常
               throw new RuntimeException(e);
           }
       }
       buff.offer(item);
       notifyAll();
    }

    @Override
    public synchronized int consume() {
        while (buff.isEmpty()) {
            try {
                wait();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new RuntimeException(e);
            }
        }
        Integer poll = buff.poll();
        notifyAll();
        return poll;
    }
}
