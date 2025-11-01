package com.evergreen.bookings.DTO;

public record TokenTransfer(String accessToken, String refreshToken, String message) { }
