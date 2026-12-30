package com.esmile.lld.problems.medium.elevator;

import java.util.ArrayList;
import java.util.List;

/**
 * 实战 14 · 电梯系统 Elevator ⭐ —— 契约式练习骨架
 *
 * <p>考点：请求队列 · SCAN 调度（沿途扫完再折返）。契约锚定 {@code Elevator} 一个类型名。
 *
 * <p>需求口径：
 * <ol>
 *   <li>构造 (minFloor, maxFloor)，初始停在 minFloor 空闲</li>
 *   <li>request(from, to) 入队；楼层越界或 from==to 抛 {@link IllegalStateException}</li>
 *   <li>run() 按调度跑完所有请求，返回停靠层序列（接人层与送达层都算停靠），跑完空闲停在最后目的层</li>
 *   <li>调度口径 = SCAN（电梯算法）：先沿当前方向服务所有顺路请求，到头折返——同方向请求不分先后全接</li>
 *   <li>YAGNI 不做：多电梯联动调度、轿厢载重、门控时序</li>
 * </ol>

     <li>线程模型：单线程（request 入队与 run 消费顺序执行），不做任何同步</li> */
public class ElevatorDemo {

    private static final List<String> FAILS = new ArrayList<>();

    public static void main(String[] args) {
        // 场景 1：从 1 层出发，顺路全接
        Elevator e1 = new Elevator(1, 10);
        e1.request(4, 8);
        e1.request(2, 6);
        check("SCAN 上行序列 [2,4,6,8] 再折返回 2",
                e1.run().equals(List.of(2, 4, 6, 8, 2)));
        check("空闲停在最后目的层 2", e1.currentFloor() == 2);

        // 场景 2：上行接两个、先送最远的
        Elevator e2 = new Elevator(1, 10);
        e2.request(5, 2);
        e2.request(7, 9);
        check("上行 [5,7,9] 折返回 2", e2.run().equals(List.of(5, 7, 9, 2)));
        check("空闲停在 2", e2.currentFloor() == 2);

        // 场景 3：空闲电梯接到纯下行请求 → 直接下行
        Elevator e3 = new Elevator(1, 10);
        e3.request(8, 3);
        e3.request(6, 1);
        check("下行顺路 [8,6,3,1]", e3.run().equals(List.of(8, 6, 3, 1)));

        // 场景 4：非法请求
        Elevator e4 = new Elevator(1, 10);
        boolean outOfRange = false;
        try {
            e4.request(0, 5);
        } catch (IllegalStateException ex) {
            outOfRange = true;
        }
        check("低于 minFloor 拒绝", outOfRange);
        boolean sameFloor = false;
        try {
            e4.request(3, 3);
        } catch (IllegalStateException ex) {
            sameFloor = true;
        }
        check("from==to 拒绝", sameFloor);
        check("空载 run 返回空表", e4.run().equals(List.of()));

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
