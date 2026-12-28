package com.esmile.lld.problems.medium.idgenerator;

import java.util.concurrent.atomic.AtomicLong;

/**
 * 单机自增 ID：从 {@code start} 起并发取号，趋势递增、不重不漏。
 * 实现手段由练习者定（Demo 只验收行为：递增、并发无重复）。
 */
public class AtomicIdGenerator implements IdGenerator {

    private final AtomicLong id;

    public AtomicIdGenerator(long start) {
        this.id = new AtomicLong(start);
    }

    @Override
    public long nextId() {
        return id.getAndIncrement();
    }
}
