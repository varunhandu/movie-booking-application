package com.evergreen.bookings.exception;

public class BookingNotPendingException extends Exception {
    public BookingNotPendingException() {
        super("This booking is not pending");
    }
    
    public BookingNotPendingException(String message) {
        super(message);
    }

}
