package com.evergreen.bookings.exception;

public class EventNotFoundException extends Exception {
    public EventNotFoundException() {
        super("This event does not exist!");
    }

    // Ensure this constructor is present
    public EventNotFoundException(String message) {
        super(message);
    }
}