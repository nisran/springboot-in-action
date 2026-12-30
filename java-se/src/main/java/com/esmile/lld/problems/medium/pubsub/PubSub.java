package com.esmile.lld.problems.medium.pubsub;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 签名即契约：方法体由练习者实现；不要改签名，辅助类自己设计。 */
public class PubSub {
    private Map<String, List<Subscriber>> subMap = new HashMap<>();

    public PubSub() {
    }

    public void createTopic(String topic) {
        if (subMap.containsKey(topic)) {
            throw new IllegalStateException("topic already exist");
        }
        subMap.put(topic, new ArrayList<>());
    }

    public void subscribe(String topic, Subscriber subscriber) {
        subMap.get(topic).add(subscriber);
    }

    public void publish(String topic, String message) {
        if (!subMap.containsKey(topic)) {
            throw new IllegalStateException("topic not found");
        }
        subMap.get(topic)
                .forEach(subscriber -> subscriber.onMessage(topic, message));
    }

    public void unsubscribe(String topic, Subscriber subscriber) {
        subMap.get(topic).remove(subscriber);
    }
}
