package com.evergreen.bookings.exception;

public class UserNotFoundException extends Exception {
    public UserNotFoundException() {
        super("This user does not exist!");
    }
    public UserNotFoundException(String message) {
        super(message);
    }
    public UserNotFoundException(String string, Exception e) {
        super(string + " " + e.getMessage());
    }
}
