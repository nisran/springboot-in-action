package com.esmile.lld.problems.easy.vendingmachine;

import java.util.ArrayList;
import java.util.List;

/**
 * 实战 5 · 自动售货机 Vending Machine —— 契约式练习骨架
 *
 * <p>考点：投币-出货状态流转（State）。契约锚定 {@code VendingMachine} 一个类型名；
 * 空壳已生成（签名即契约），方法体由你实现，辅助类/内部结构仍由你从零设计——
 * 状态建模自由（显式 State 枚举、状态表或字段推导均可），
 * 题解另见 docs/interview/07-LLD/problems/easy/vending-machine.html。
 *
 * <p>需求口径（每条都有 Demo 验收对应）：
 * <ol>
 *   <li>构造：{@code new VendingMachine()} 无参；流程 restock(slot, qty, price) 上货 →
 *       insertCoin(cents) 投币 → select(slot) 选商品 → dispense() 出货找零 / cancel() 退币复位</li>
 *   <li>select 双守卫、均抛 {@link IllegalStateException}：售罄（qty = 0 或货道未上货）直接抛，
 *       贴现实是按钮灰掉；已有未关闭的交易再 select 也抛，防止两笔叠着</li>
 *   <li>dispense 前置条件：已选商品且余额 ≥ 价格；未选商品或余额不足（含未投币）抛
 *       {@link IllegalStateException}</li>
 *   <li>dispense 失败释放选择、余额保留（cancel 仍可全额退）；dispense 成功 = 找零 = 余额 − 价格、
 *       余额清零、库存 -1，且选中保留——交易停在已出货态（DISPENSED），需 cancel 关闭
 *       （Demo 场景「售罄商品选择拒绝」的抛出来自这条交易未关闭守卫，不是库存空）</li>
 *   <li>cancel 任意状态安全：退回全部余额并复位，无币时返回 0 也合法</li>
 *   <li>余额恰好等于价格时找零 0，同一公式不特判</li>
 *   <li>金额一律 int 分（cents），禁 double</li>
 *   <li>线程模型：单线程（真实售货机物理上面板互斥），不做任何同步</li>
 * </ol>
 *
 * <p>YAGNI（Demo 不验收，实现者自行决定）：多币种、纸币、找零库存校验（默认零钱无限）、
 * 远程补货。
 */
public class VendingMachineDemo {

    private static final List<String> FAILS = new ArrayList<>();

    public static void main(String[] args) {
        VendingMachine vm = new VendingMachine();
        vm.restock("A1", 2, 150);
        vm.restock("B2", 1, 200);

        boolean noCoin = false;
        try {
            vm.select("A1");
            vm.dispense();
        } catch (IllegalStateException e) {
            noCoin = true;
        }
        check("未投币出货拒绝", noCoin);

        // 余额不足 → 出货拒绝，cancel 全额退币
        vm.insertCoin(100);
        vm.select("A1");
        boolean insufficient = false;
        try {
            vm.dispense();
        } catch (IllegalStateException e) {
            insufficient = true;
        }
        check("余额不足拒绝出货", insufficient);
        check("cancel 退回 100", vm.cancel() == 100);

        // 正常出货：200 买 150 → 找零 50
        vm.insertCoin(100);
        vm.insertCoin(100);
        vm.select("A1");
        check("出货找零 50", vm.dispense() == 50);
        check("库存扣到 1", vm.stock("A1") == 1);

        // 售罄：select 直接拒绝
        vm.insertCoin(100);
        vm.insertCoin(100);
        boolean soldOut = false;
        try {
            vm.select("A1");
        } catch (IllegalStateException e) {
            soldOut = true;
        }
        check("售罄商品选择拒绝", soldOut);
        vm.cancel();

        // cancel 复位后再来一遍完整流程
        vm.insertCoin(200);
        vm.select("B2");
        check("B2 无需找零", vm.dispense() == 0);
        check("无币 cancel 返回 0", vm.cancel() == 0);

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
