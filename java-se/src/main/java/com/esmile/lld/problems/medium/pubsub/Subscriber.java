package com.esmile.lld.problems.medium.pubsub;

/** 签名即契约：方法体由练习者实现；不要改签名，辅助类自己设计。 */
public interface Subscriber {

    void onMessage(String topic, String message);
}
