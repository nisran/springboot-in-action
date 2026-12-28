package com.esmile.lld.problems.medium.idgenerator;

/** 签名即契约：实现类由练习者实现；口径与位布局见各类 javadoc。 */
public interface IdGenerator {

    /** 全局唯一、趋势递增的 ID。 */
    long nextId();
}
