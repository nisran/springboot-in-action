package com.esmile.lld.problems.easy.parkinglot;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 实战 1 · 停车场 Parking Lot ⭐ —— 契约式练习骨架（LLD = Low-Level Design，低阶设计）
 *
 * <p>玩法：本文件是唯一验收标准——空壳已生成（签名即契约），方法体由你实现；辅助类/内部结构仍由你从零设计，让 Demo 编译通过且 main 全 PASS。
 * 完整题解在打样页 docs/interview/07-LLD/problems/easy/parking-lot.html（含类图与复盘），
 * 纪律：先自己设计，再对照复盘。
 *
 * <p>需求口径（每条都有 Demo 验收对应）：
 * <ol>
 *   <li>构造：{@code new ParkingLot(int floorCount, Map<VehicleType,Integer> perFloorSpec,
 *       Map<VehicleType,BigDecimal> hourlyRate, Clock clock)}——层数、每层车位规格、各车型
 *       元/小时费率、时钟全部构造注入；Demo 用 2 层同规格：每层摩托位 1、汽车位 2、卡车位 1；
 *       入场/计费时刻一律取注入 {@link Clock}（Demo 用可拨时钟验证计费）</li>
 *   <li>车型 = 摩托/汽车/卡车（{@code Car / Motorcycle / Truck}，车牌构造定死），费率不同；
 *       适配矩阵 摩托→[摩托,汽车,卡车]、汽车→[汽车,卡车]、卡车→[卡车]；
 *       本类车位满时按矩阵溢出到兼容位（Demo：摩托第 3~4 辆落汽车位、汽车落卡车位）</li>
 *   <li>enter(vehicle) → {@code Ticket}：系统分配车位并出票；找位策略可插拔（Demo 不校验选了
 *       哪个位，只校验能停/拒绝）；无兼容空位 = 满场，返回 null（拒绝入场）</li>
 *   <li>pay(ticket) → {@code BigDecimal}（元）：按小时计费、向上取整、最低 1 小时；时长 =
 *       pay 时刻 − 入场时刻（Demo：90 分钟收 2 小时）；付款即登记已付</li>
 *   <li>exit(ticket)：必须先付——未付或重复出场抛 {@link IllegalStateException}（票一次性核销）；
 *       出场成功释放车位</li>
 *   <li>并发：enter/exit 会被多线程同时调（Demo：多入口抢最后一个车位），必须并发正确——
 *       恰好一人成功、不超卖；用什么手段由实现者定</li>
 *   <li>金额一律 {@code BigDecimal}（十进制精确小数），禁 double</li>
 * </ol>
 *
 * <p>Demo 锚定的 6 个类型名：{@code ParkingLot / Ticket / VehicleType / Car / Motorcycle / Truck}，
 * 其余类怎么拆（Floor 层级、策略接口叫什么、用不用 CAS = Compare-And-Swap，比较并交换）全由你设计。
 * 若建子包，给本文件补 import 即可。
 *
 * <p>YAGNI（You Aren't Gonna Need It，你不会需要它；Demo 不验收，实现者自行决定）：
 * 车牌识别、线上预约、月卡、多场联动、DisplayBoard 观察者推送（题解 §04 点名的陷阱：每次
 * 占位/释放后主动刷新计数就够，别急着上观察者）；EntrancePanel/Kiosk/ExitPanel 设备薄壳
 * 是否建模由你定，Demo 只走领域层 API；票号格式、Clock 时区、重复 pay/对已出场票 pay 的语义。
 */
public class ParkingLotDemo {

    private static final List<String> FAILS = new ArrayList<>();

    public static void main(String[] args) throws Exception {
        TestClock clock = new TestClock(Instant.parse("2026-12-25T10:00:00Z"));
        ParkingLot lot = new ParkingLot(
                2, // 楼层数
                Map.of(VehicleType.MOTORCYCLE, 1, VehicleType.CAR, 2, VehicleType.TRUCK, 1), // 每层车位规格
                Map.of(VehicleType.MOTORCYCLE, bd("5"), VehicleType.CAR, bd("10"), VehicleType.TRUCK, bd("15")), // 元/小时
                clock);

        // 场景 1 · 入场找位出票
        Ticket c1 = lot.enter(new Car("京A11111"));
        check("S1 入场出票", c1 != null);

        // 场景 2 · 摩托溢出停汽车位（摩托位共 2 个，第 3~4 辆应落进汽车位）
        Ticket m1 = lot.enter(new Motorcycle("京B00001"));
        Ticket m2 = lot.enter(new Motorcycle("京B00002"));
        Ticket m3 = lot.enter(new Motorcycle("京B00003")); // 摩托位满 → 落汽车位
        Ticket m4 = lot.enter(new Motorcycle("京B00004"));
        check("S2 摩托溢出用汽车位", m1 != null && m2 != null && m3 != null && m4 != null);

        // 场景 3 · 停满剩余汽车位与一个卡车位（此时全场只剩 1 个卡车位空着）
        Ticket c2 = lot.enter(new Car("京A22222")); // 汽车位满
        Ticket t1 = lot.enter(new Truck("京C33333"));
        check("S3 汽车与卡车入场", c2 != null && t1 != null);

        // 场景 4 · 兼容矩阵：汽车可落卡车位（汽车→[汽车,卡车]），停完后全场满
        Ticket c3 = lot.enter(new Car("京A33333"));
        check("S4 汽车落卡车位", c3 != null);

        // 场景 5 · 满场拒绝
        check("S5 汽车满场拒绝", lot.enter(new Car("京A44444")) == null);
        check("S5 摩托满场拒绝", lot.enter(new Motorcycle("京B00005")) == null);

        // 场景 6 · 计费：90 分钟向上取整 2 小时（汽车 2×10=20，摩托 2×5=10）
        clock.advance(Duration.ofMinutes(90));
        check("S6 汽车费 20.00", lot.pay(c1).compareTo(bd("20")) == 0);
        check("S6 摩托费 10.00", lot.pay(m1).compareTo(bd("10")) == 0);

        // 场景 7 · 未付拒绝出场 + 付费出场释放车位 + 票据一次性核销
        boolean unpaidRejected = false;
        try {
            lot.exit(c2);
        } catch (IllegalStateException e) {
            unpaidRejected = true;
        }
        check("S7 未付拒绝出场", unpaidRejected);
        lot.exit(c1); // c1 已付：放行并释放一个汽车位
        boolean doubleExit = false;
        try {
            lot.exit(c1);
        } catch (IllegalStateException e) {
            doubleExit = true;
        }
        check("S7 票据一次性核销", doubleExit);

        // 场景 8 · 多入口并发抢最后一个汽车位：恰好一人成功（不超卖）
        AtomicInteger success = new AtomicInteger();
        int racers = 2;
        CountDownLatch gate = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(racers);
        for (int i = 0; i < racers; i++) {
            String plate = "京E0000" + i;
            new Thread(() -> {
                try {
                    gate.await();
                    if (lot.enter(new Car(plate)) != null) {
                        success.incrementAndGet();
                    }
                } catch (InterruptedException ignored) {
                    // 演示线程不响应中断
                } finally {
                    done.countDown();
                }
            }).start();
        }
        gate.countDown();
        done.await(5, TimeUnit.SECONDS);
        check("S8 并发抢位不超卖（恰好 1 人成功）", success.get() == 1);

        System.out.println(FAILS.isEmpty() ? "ALL PASS" : "FAILURES: " + FAILS);
        System.exit(FAILS.isEmpty() ? 0 : 1);
    }

    private static void check(String name, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + name);
        if (!ok) {
            FAILS.add(name);
        }
    }

    private static BigDecimal bd(String v) {
        return new BigDecimal(v);
    }

    /** 可拨时钟：计费用时长可确定性构造 */
    private static final class TestClock extends Clock {
        private Instant now;

        TestClock(Instant start) {
            this.now = start;
        }

        void advance(Duration d) {
            now = now.plus(d);
        }

        @Override
        public Instant instant() {
            return now;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }
    }
}
