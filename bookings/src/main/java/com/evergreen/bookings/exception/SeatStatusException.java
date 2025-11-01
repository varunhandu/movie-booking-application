package com.evergreen.bookings.exception;

import com.evergreen.bookings.DTO.SeatStatus;

public class SeatStatusException extends Exception {
    public SeatStatusException() {
        super("Expected seat status is not available");
    }

    public SeatStatusException(SeatStatus want, SeatStatus got) {
        super("Expected seat status: " + want + ", but got: " + got);
    }

    // Add this constructor
    public SeatStatusException(String message) {
        super(message);
    }
}