package com.evergreen.bookings.exception;

public class BookingNotFoundException extends Exception {
    public BookingNotFoundException() {
        super("This booking does not exist");
    }
    public BookingNotFoundException(String message) {
        super(message);
    }
}
