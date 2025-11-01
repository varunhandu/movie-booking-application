package com.evergreen.bookings.DTO;

import java.util.List;
import java.util.UUID;

public class BackendBookingConfirmation {
    private UUID bookingId; // Using UUID to match Booking entity
    private String message;
    private List<String> bookedSeatNumbers;
    private double totalCost;

    public BackendBookingConfirmation(UUID bookingId, String message, List<String> bookedSeatNumbers, double totalCost) {
        this.bookingId = bookingId;
        this.message = message;
        this.bookedSeatNumbers = bookedSeatNumbers;
        this.totalCost = totalCost;
    }

    // Getters
    public UUID getBookingId() {
        return bookingId;
    }

    public String getMessage() {
        return message;
    }

    public List<String> getBookedSeatNumbers() {
        return bookedSeatNumbers;
    }

    public double getTotalCost() {
        return totalCost;
    }

    // Setters (optional, depends if you construct directly)
    public void setBookingId(UUID bookingId) {
        this.bookingId = bookingId;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public void setBookedSeatNumbers(List<String> bookedSeatNumbers) {
        this.bookedSeatNumbers = bookedSeatNumbers;
    }

    public void setTotalCost(double totalCost) {
        this.totalCost = totalCost;
    }
}