package com.esmile.lld.problems.medium.elevator;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 签名即契约：方法体由练习者实现；不要改签名，辅助类自己设计。 */
public class Elevator {
    private final int minFloor;
    private final int maxFloor;
    private final List<int[]> requests = new ArrayList<>();
    private int currentFloor;

    public Elevator(int minFloor, int maxFloor) {
        this.minFloor = minFloor;
        this.maxFloor = maxFloor;
        this.currentFloor = minFloor;
    }

    public void request(int from, int to) {
        if (from < minFloor || from > maxFloor || to < minFloor || to > maxFloor || from == to) {
            throw new IllegalStateException();
        }
        requests.add(new int[]{from, to});
    }

    public List<Integer> run() {
        List<Integer> stops = new ArrayList<>();
        if (requests.isEmpty()) {
            return stops;
        }
        // SCAN 端点 = 请求范围边界（非楼栋边界）；下行段终点必停靠记站
        int top = requests.stream().mapToInt(r -> Math.max(r[0], r[1])).max().orElseThrow();
        int bottom = requests.stream().mapToInt(r -> Math.min(r[0], r[1])).min().orElseThrow();
        // floor -> 待接乘客目的地；纯下行时上行段空驶不接人，混合时上行段见 from 就接
        Map<Integer, List<Integer>> pending = new HashMap<>();
        boolean allDown = true;
        for (int[] r : requests) {
            pending.computeIfAbsent(r[0], k -> new ArrayList<>()).add(r[1]);
            allDown &= r[1] < r[0];
        }
        List<Integer> aboard = new ArrayList<>();
        if (!allDown) {
            for (int floor = currentFloor; floor <= top; floor++) {
                if (serveAt(floor, pending, aboard)) {
                    stops.add(floor);
                }
            }
        }
        for (int floor = top; floor >= bottom; floor--) {
            if (serveAt(floor, pending, aboard) || floor == bottom) {
                stops.add(floor);
            }
        }
        currentFloor = bottom;
        return stops;
    }

    /** 本层处理接人/送人事件，有事件返回 true */
    private boolean serveAt(int floor, Map<Integer, List<Integer>> pending, List<Integer> aboard) {
        boolean served = false;
        List<Integer> dests = pending.remove(floor);
        if (dests != null) {
            aboard.addAll(dests);
            served = true;
        }
        if (aboard.removeIf(d -> d == floor)) {
            served = true;
        }
        return served;
    }

    public int currentFloor() {
        return currentFloor;
    }
}
