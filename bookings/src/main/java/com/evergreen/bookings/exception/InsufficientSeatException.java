package com.evergreen.bookings.exception;

public class InsufficientSeatException extends Exception {
    public InsufficientSeatException(int availableSeats, int bookedSeats) {
        super("Number of booked seats is greater than number of available seats." + 
            "\nAvailable Seats = " + availableSeats + 
            "\nBooked Seats = " + bookedSeats);
    }
}
