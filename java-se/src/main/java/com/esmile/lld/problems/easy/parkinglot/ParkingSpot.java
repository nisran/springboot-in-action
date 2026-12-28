package com.esmile.lld.problems.easy.parkinglot;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.concurrent.atomic.AtomicBoolean;

@Data
public class ParkingSpot {
    private int floor;
    private final VehicleType vehicleType;
    private final String SpotNo;
    private final AtomicBoolean isParked = new AtomicBoolean(false);

    public ParkingSpot(int floor, VehicleType vehicleType, String spotNo) {
        this.floor = floor;
        this.vehicleType = vehicleType;
        this.SpotNo = spotNo;
    }
}

