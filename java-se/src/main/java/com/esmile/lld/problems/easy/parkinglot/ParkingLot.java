package com.esmile.lld.problems.easy.parkinglot;


import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

import static com.esmile.lld.problems.easy.parkinglot.VehicleType.*;

/** 签名即契约：方法体由练习者实现；不要改签名，辅助类自己设计。 */
public class ParkingLot {
    //    private final int floorCount;
    private final List<ParkingSpot> parkingSpots;
    private final Map<VehicleType, BigDecimal> hourlyRate;
    private final Clock clock;

    private final Map<Vehicle, Ticket> tickets = new ConcurrentHashMap<>();

    public ParkingLot(int floorCount, Map<VehicleType, Integer> perFloorSpec,
                      Map<VehicleType, BigDecimal> hourlyRate, Clock clock) {
        if (floorCount < 1) {
            throw new IllegalArgumentException("floorCount must be greater than 0");
        }

//        this.floorCount = floorCount;
        this.parkingSpots = initParkingSpots(floorCount, perFloorSpec);
        this.hourlyRate = hourlyRate;
        this.clock = clock;
    }

    public Ticket enter(Vehicle vehicle) {
        if (tickets.size() == parkingSpots.size()) {
            return null;
        }
        ParkingSpot spot = findSpot(vehicle);
        if (spot == null) {
            return null;
        }
        Ticket ticket = new Ticket(vehicle, spot, LocalDateTime.now(clock));
        tickets.put(vehicle, ticket);
        return ticket;
    }

    public BigDecimal pay(Ticket ticket) {
        if (!TicketStatus.Entered.equals(ticket.getTicketStatus())) {
            throw new IllegalStateException("Ticket status is already entered");
        }
        LocalDateTime paidTime = LocalDateTime.now(clock);
        ticket.setPaidTime(paidTime);
        ticket.setTicketStatus(TicketStatus.Paid);

        long minutes = Duration.between(ticket.getEnterTime(),paidTime).toMinutes();
        long hours = Math.max(1, (minutes + 59) / 60);
        BigDecimal parkingFee = hourlyRate.get(ticket.getVehicle().getVehicleType()).multiply(BigDecimal.valueOf(hours));
        ticket.setParkingFee(parkingFee);
        return parkingFee;
    }

    public void exit(Ticket ticket) {
        if (!TicketStatus.Paid.equals(ticket.getTicketStatus())) {
            throw new IllegalStateException("Ticket status is already entered");
        }
        ticket.setExitTime(LocalDateTime.now(clock));
        ticket.setTicketStatus(TicketStatus.Exited);
        ticket.getParkingSpot().getIsParked().set(false);
        tickets.remove(ticket.getVehicle());
    }

    private List<ParkingSpot> initParkingSpots(int floorCount, Map<VehicleType, Integer> perFloorSpec) {
        ArrayList<ParkingSpot> spots = new ArrayList<>();
        perFloorSpec.keySet().forEach(vehicleType -> {
            Integer perCount = perFloorSpec.get(vehicleType);
            if (perCount == null) {

            }
            String suffix = vehicleType.name().substring(0, 1);
            for (int i = 1; i <= floorCount; i++) {
                for (int j = 1; j <= perCount; j++) {
                    String spotNo = suffix + "-" + i + "-" + j;
                    spots.add(new ParkingSpot(i, vehicleType, spotNo));
                }
            }
        });
        System.out.println("parking spots initialized，size: "+spots.size()+"\ndetails: + "+spots);
        return spots;
    }

    /** 找位按适配矩阵降级；占用以 CAS 胜负为准，失败换位重试，不阻塞。 */
    private ParkingSpot findSpot(Vehicle vehicle) {
        switch (vehicle.getVehicleType()) {
            case MOTORCYCLE:
                return tryOccupy(MOTORCYCLE, CAR, TRUCK);
            case CAR:
                return tryOccupy(CAR, TRUCK);
            case TRUCK:
                return tryOccupy(TRUCK);
            default:
                return null;
        }
    }

    private ParkingSpot tryOccupy(VehicleType... types) {
        for (VehicleType type : types) {
            ParkingSpot candidate;
            while ((candidate = scanFree(type)) != null) {
                if (candidate.getIsParked().compareAndSet(false, true)) {
                    return candidate;
                }
                // CAS 失败 = 被抢，重扫瞄下一个空位
            }
        }
        return null;
    }

    private ParkingSpot scanFree(VehicleType type) {
        return parkingSpots.stream()
                .filter(s -> !s.getIsParked().get())
                .filter(s -> type.equals(s.getVehicleType()))
                .findAny()
                .orElse(null);
    }
}