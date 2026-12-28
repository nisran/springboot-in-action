package com.esmile.lld.problems.easy.parkinglot;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 签名即契约：方法体由练习者实现；不要改签名，辅助类自己设计。 */
@Data
@AllArgsConstructor
public class Ticket {
    private final Vehicle vehicle;
    private final ParkingSpot parkingSpot;
    private final LocalDateTime enterTime;
    private LocalDateTime exitTime;
    private LocalDateTime paidTime;
    private BigDecimal parkingFee;
    private TicketStatus ticketStatus;

    public Ticket(Vehicle vehicle, ParkingSpot spot, LocalDateTime enterTime){
        this.vehicle = vehicle;
        this.parkingSpot = spot;
        this.enterTime = enterTime;
        this.setTicketStatus(ticketStatus.Entered);
    }

}