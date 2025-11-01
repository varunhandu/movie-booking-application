package com.evergreen.bookings.DTO;

public class Seat {
    private String seatName;
    private SeatStatus status;

    public Seat() {
        
    }
    public Seat(String seatName, SeatStatus status) {
        this.seatName = seatName;
        this.status = status;
    }
    public String getSeatName() {
        return seatName;
    }
    public void setSeatName(String seatName) {
        this.seatName = seatName;
    }
    public SeatStatus getStatus() {
        return status;
    }
    public void setStatus(SeatStatus status) {
        this.status = status;
    }

}
