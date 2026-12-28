package com.esmile.lld.problems.medium.idgenerator;

import java.time.Clock;

/**
 * 雪花 Snowflake ID。
 *
 * <p>64 位布局：1 符号位(恒 0) + 41 位毫秒时间戳 + 10 位机器 ID + 12 位毫秒内序列号
 * <pre>
 *  63      62              22   21         12   11          0
 *  [0]     [---- 41 ts ----]  [-- 10 mid --]  [-- 12 seq --]
 * </pre>
 *
 * <p>约定：时间戳 = 毫秒 − {@link #EPOCH}；同毫秒序列号从 0 起递增；序列耗尽等到下一毫秒；
 * 时钟回拨（当前毫秒 &lt; 上次毫秒）抛 {@link IllegalStateException}；时刻一律取注入 {@link Clock}。
 * 并发手段由练习者定（Demo 只验收行为：递增、并发无重复、回拨拒绝）。
 */
public class SnowflakeIdGenerator implements IdGenerator {

    /** 自定义纪元 2026-01-01T00:00:00Z。别用 Unix 纪元——41 位毫秒从 1970 起算撑不过 2039。 */
    public static final long EPOCH = 1767225600000L;

    private static final long SEQ_BITS = 12;
    private static final long SEQ_MASK = (1L << SEQ_BITS) - 1; // 0xFFF，12 位序列裁剪
    private static final long TS_SHIFT = 22;                   // 41 位 ts 整体左移 = 10 + 12

    private final long machineId;
    private final Clock clock;

    private long lastTimestamp = -1;
    private long sequence;

    public SnowflakeIdGenerator(long machineId, Clock clock) {
        this.machineId = machineId;
        this.clock = clock;
    }

    @Override
    public synchronized long nextId() {
        long now = clock.instant().toEpochMilli();
        if (now < lastTimestamp) {
            throw new IllegalStateException("时钟回拨 " + (lastTimestamp - now) + "ms，拒绝发号");
        }
        if (now == lastTimestamp) {
            sequence = (sequence + 1) & SEQ_MASK;
            if (sequence == 0) {
                do {
                    now = clock.instant().toEpochMilli();
                } while (now <= lastTimestamp); // 4096 耗尽，自旋等下一毫秒
            }
        } else {
            sequence = 0;
        }
        lastTimestamp = now;
        return ((now - EPOCH) << TS_SHIFT) | (machineId << SEQ_BITS) | sequence;
    }
}
