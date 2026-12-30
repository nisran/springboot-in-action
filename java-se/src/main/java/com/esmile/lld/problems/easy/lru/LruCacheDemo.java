package com.esmile.lld.problems.easy.lru;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.PriorityQueue;

/**
 * 实战 4 · LRU 缓存 ⭐ —— 契约式练习骨架
 *
 * <p>考点：手写「HashMap 定位 + 双向链表维护使用序」。契约锚定 {@code LruCache<K,V>}
 * 一个类型名，题解另见 docs/interview/05-dsa/17。
 *
 * <p>需求口径（每条都有 Demo 验收对应）：
 * <ol>
 *   <li>构造：{@code new LruCache<>(int maxSize)}，容量构造时定死，≤0 抛 IllegalArgumentException</li>
 *   <li>LRU = Least Recently Used（最久未使用）：容量满时 put 新键，驱逐最久未被使用的键</li>
 *   <li>put(k, v)：新键插入并置为最新；已存在键 = 更新值并置为最新（不触发驱逐）</li>
 *   <li>get(k)：命中返回值并把该键置为最新；未命中返回 null</li>
 *   <li>size()：当前条数，恒 ≤ maxSize</li>
 *   <li>TTL：{@code put(k, v, Duration)} 按 key 独立计时，过期即 get 不到且被移除；
 *       {@code put(k, v)} 永不过期；put 前先清过期腾容量，不驱逐活条目</li>
 *   <li>线程模型：单线程，不做任何同步（并发版另题，在 lld/concurrency）</li>
 *   <li>复杂度：纯 LRU 全 O(1)；TTL 叠加后 put O(log n)（过期堆的排序代价）</li>
 * </ol>
 *
 * <p>练习纪律：不许用 {@code LinkedHashMap} 的 accessOrder / removeEldestEntry 蹭现成
 * LRU——那等于跳过考点；链表手写、O(1) 靠「HashMap 里存链表节点引用」这一步，面试官
 * 就追问这里。
 *
 * <p>YAGNI（Demo 不验收，实现者自行决定）：null 键 / null 值语义。
 */
class LruCache<K, V> {
    private final HashMap<K, Node<K, V>> cache;
    // 只收带 TTL 的节点：null expireAt 永不过期，不进堆，省掉排序特判
    private final PriorityQueue<Node<K, V>> expiryHeap;
    private final Node<K, V> head; // 哨兵：head.next = 最久未使用
    private final Node<K, V> tail; // 哨兵：tail.prev = 最新
    private final int capacity;

    LruCache(int capacity) {
        if (capacity <= 0) {
            throw new IllegalArgumentException("maxSize must be positive: " + capacity);
        }
        this.capacity = capacity;
        this.cache = new HashMap<>(capacity);
        this.expiryHeap = new PriorityQueue<>(Comparator.comparing((Node<K, V> n) -> n.expireAt));
        this.head = new Node<>(null, null, null);
        this.tail = new Node<>(null, null, null);
        head.next = tail;
        tail.prev = head;
    }

    V put(K key, V value) {
        return put(key, value, null);
    }

    V put(K key, V value, Duration ttl) {
        cleanExpired();
        Node<K, V> old = cache.get(key);
        V oldValue = null;
        if (old != null) {
            // expireAt 是 final，不能原地改（堆序会乱）：更新 = 换新节点全量替换，不驱逐
            oldValue = old.value;
            unlink(old);
        } else if (cache.size() >= capacity) {
            evictFirst();
        }
        Instant expireAt = ttl == null ? null : Instant.now().plus(ttl);
        Node<K, V> node = new Node<>(key, value, expireAt);
        cache.put(key, node);
        addToLast(node);
        if (expireAt != null) {
            expiryHeap.add(node);
        }
        return oldValue;
    }

    V get(K key) {
        cleanExpired();
        Node<K, V> node = cache.get(key);
        if (node == null) {
            return null;
        }
        moveToLast(node);
        return node.value;
    }

    int size() {
        cleanExpired();
        return cache.size();
    }

    /** 堆驱动惰性清理：堆顶没过期则全没过期；孤儿节点（被更新/驱逐的旧节点）引用比对后丢弃 */
    private void cleanExpired() {
        Instant now = Instant.now();
        while (!expiryHeap.isEmpty() && expiryHeap.peek().expireAt.isBefore(now)) {
            Node<K, V> node = expiryHeap.poll();
            if (cache.get(node.key) != node) {
                continue;
            }
            unlink(node);
            cache.remove(node.key);
        }
    }

    private void evictFirst() {
        Node<K, V> eldest = head.next;
        unlink(eldest);
        cache.remove(eldest.key);
        // 堆里的旧节点成孤儿，cleanExpired 兜底
    }

    // 双向链表原语：哨兵保证 prev/next 恒非 null，无需判空
    private void unlink(Node<K, V> node) {
        node.prev.next = node.next;
        node.next.prev = node.prev;
    }

    private void addToLast(Node<K, V> node) {
        node.prev = tail.prev;
        node.next = tail;
        tail.prev.next = node;
        tail.prev = node;
    }

    private void moveToLast(Node<K, V> node) {
        unlink(node);
        addToLast(node);
    }

    static class Node<K, V> {
        final K key;
        V value;
        final Instant expireAt; // null = 永不过期
        Node<K, V> prev;
        Node<K, V> next;

        Node(K key, V value, Instant expireAt) {
            this.key = key;
            this.value = value;
            this.expireAt = expireAt;
        }
    }
}

public class LruCacheDemo {

    private static final List<String> FAILS = new ArrayList<>();

    public static void main(String[] args) throws InterruptedException {
        // —— 纯 LRU ——
        LruCache<String, Integer> cache = new LruCache<>(2);
        cache.put("a", 1);
        cache.put("b", 2);
        check("容量内都能命中", cache.get("b") == 2 && cache.get("a") == 1);  // 先 b 后 a：a 刷新为最新，b 成最久未使用

        // a 刚被 get 刷新过 → 最久未使用的是 b → 驱逐 b
        cache.put("c", 3);
        check("驱逐最久未使用的 b", cache.get("b") == null);
        check("刷新过新近度的 a 存活", cache.get("a") == 1);
        check("新键 c 命中", cache.get("c") == 3);
        check("size 恒等于容量", cache.size() == 2);

        // put 已存在键 = 更新并刷新
        cache.put("a", 9);
        check("put 更新值", cache.get("a") == 9);
        cache.put("d", 4);
        check("更新过的 a 不被驱逐", cache.get("a") == 9 && cache.get("c") == null);

        LruCache<String, Integer> tiny = new LruCache<>(1);
        tiny.put("x", 1);
        tiny.put("y", 2);
        check("容量 1：后者驱逐前者", tiny.get("x") == null && tiny.get("y") == 2);

        try {
            new LruCache<>(0);
            check("capacity<=0 抛 IllegalArgumentException", false);
        } catch (IllegalArgumentException e) {
            check("capacity<=0 抛 IllegalArgumentException", true);
        }

        // 容量满时更新最久未使用键自身：不驱逐任何条目
        LruCache<String, Integer> upd = new LruCache<>(2);
        upd.put("m", 1);
        upd.put("n", 2);
        upd.get("m");            // n 沉为最久未使用
        upd.put("n", 9);
        check("更新最久未使用键不驱逐别人", upd.get("m") == 1 && upd.get("n") == 9 && upd.size() == 2);

        // —— TTL ——
        LruCache<String, Integer> ttl = new LruCache<>(3);
        ttl.put("a", 1, Duration.ofMillis(80));
        ttl.put("b", 2);
        check("TTL 内命中", ttl.get("a") == 1);
        Thread.sleep(150);
        check("过期后 get 不到", ttl.get("a") == null);
        check("过期条目不再计入 size", ttl.size() == 1);
        check("永不过期的键存活", ttl.get("b") == 2);

        LruCache<String, Integer> renew = new LruCache<>(3);
        renew.put("k", 1, Duration.ofMillis(80));
        Thread.sleep(50);
        renew.put("k", 9, Duration.ofMillis(300));   // 更新即续命
        Thread.sleep(80);                             // 原命已过
        check("续命后仍命中且拿到新值", renew.get("k") == 9);

        // 过期先还容量，不冤杀活条目
        LruCache<String, Integer> freed = new LruCache<>(2);
        freed.put("x", 1, Duration.ofMillis(80));
        freed.put("y", 2);
        Thread.sleep(150);
        freed.put("z", 3);                            // x 已过期：腾坑后 y 不被驱逐
        check("过期腾容量：活条目存活", freed.get("y") == 2 && freed.get("z") == 3);
        check("过期腾容量后 size", freed.size() == 2);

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
