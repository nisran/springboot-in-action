package com.esmile.lld.problems.easy.parkinglot;

import lombok.AllArgsConstructor;
import lombok.Data;

/** 签名即契约：方法体由练习者实现；不要改签名，辅助类自己设计。 */
@Data
@AllArgsConstructor
public abstract class Vehicle {
    private final VehicleType vehicleType;
    private final String plate;
}
