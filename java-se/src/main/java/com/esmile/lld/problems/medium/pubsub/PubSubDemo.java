package com.esmile.lld.problems.medium.pubsub;

import java.util.ArrayList;
import java.util.List;

/**
 * 实战 13 · 发布订阅系统 Pub/Sub ⭐ —— 契约式练习骨架
 *
 * <p>考点：Topic 解耦 · 订阅者管理（Observer 观察者视角）。契约锚定
 * {@code PubSub / Subscriber} 两个类型名。
 *
 * <p>需求口径：
 * <ol>
 *   <li>Subscriber 接口：onMessage(topic, message)；同一 topic 可多订阅者，投递互不影响</li>
 *   <li>publish 对该 topic 全部订阅者按订阅顺序投递，同 topic 内消息有序</li>
 *   <li>unsubscribe 后不再收该 topic；不同 topic 隔离</li>
 *   <li>未创建的 topic：publish / subscribe 都抛 {@link IllegalStateException}；重复 createTopic 抛</li>
 *   <li>本 Demo 定死「同步投递」保证确定性——真实实现可异步 + 每订阅者队列（09 页并发篇 design#6 是并发版）</li>
 *   <li>YAGNI 不做：消息持久化、消费者组、重试</li>
 * </ol>

     <li>线程模型：单线程同步投递，不做任何同步（异步并发版另题，在 lld/concurrency/design/AsyncPubSub）</li> */
public class PubSubDemo {

    private static final List<String> FAILS = new ArrayList<>();

    static final class Collector implements Subscriber {
        final List<String> seen = new ArrayList<>();

        @Override
        public void onMessage(String topic, String message) {
            seen.add(topic + ":" + message);
        }
    }

    public static void main(String[] args) {
        PubSub ps = new PubSub();
        ps.createTopic("orders");
        Collector s1 = new Collector();
        Collector s2 = new Collector();
        ps.subscribe("orders", s1);
        ps.subscribe("orders", s2);

        ps.publish("orders", "o1");
        ps.publish("orders", "o2");
        check("s1 按序收全", s1.seen.equals(List.of("orders:o1", "orders:o2")));
        check("s2 按序收全", s2.seen.equals(List.of("orders:o1", "orders:o2")));

        // 不同 topic 隔离
        ps.createTopic("payments");
        Collector s3 = new Collector();
        ps.subscribe("payments", s3);
        ps.publish("payments", "p1");
        check("其他订阅者不受影响", s1.seen.size() == 2 && s2.seen.size() == 2);
        check("payments 订阅者收到", s3.seen.equals(List.of("payments:p1")));

        // 退订
        ps.unsubscribe("orders", s1);
        ps.publish("orders", "o3");
        check("退订后不再收", s1.seen.size() == 2);
        check("未退订的继续收", s2.seen.equals(List.of("orders:o1", "orders:o2", "orders:o3")));

        boolean unknownTopic = false;
        try {
            ps.publish("ghost", "x");
        } catch (IllegalStateException e) {
            unknownTopic = true;
        }
        check("未创建 topic 发布拒绝", unknownTopic);
        boolean duplicateTopic = false;
        try {
            ps.createTopic("orders");
        } catch (IllegalStateException e) {
            duplicateTopic = true;
        }
        check("重复建 topic 拒绝", duplicateTopic);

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
