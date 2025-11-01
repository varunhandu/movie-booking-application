package com.evergreen.bookings.controller;

import java.security.SignatureException; // Import for manual verification
import javax.crypto.Mac; // Import for manual verification
import javax.crypto.spec.SecretKeySpec; // Import for manual verification
import org.apache.commons.codec.binary.Hex; // For Hex encoding, add dependency if not present

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.json.JSONArray;
import org.json.JSONObject; 
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.evergreen.bookings.DTO.BookingStatus;
import com.evergreen.bookings.DTO.VerifyPaymentPayload; 
import com.evergreen.bookings.DTO.BackendBookingConfirmation; 
import com.evergreen.bookings.entity.Booking;
import com.evergreen.bookings.exception.EventNotFoundException;
import com.evergreen.bookings.exception.InsufficientSeatException;
import com.evergreen.bookings.exception.UserNotFoundException;
import com.evergreen.bookings.repository.BookingRepo;
import com.evergreen.bookings.service.BookingService;
import com.razorpay.Order;
import com.razorpay.RazorpayClient;
import com.razorpay.RazorpayException;
// import com.razorpay.Utils; // We will do manual verification

@RestController
@RequestMapping("/api/booking")
public class BookingController {
    private static final double COMMISSION_RATE = 0.05; 

    @Autowired
    BookingService bookingService;
    @Autowired
    BookingRepo bookingRepo;

    @Value("${razorpay.key-id}")
    private String KEY_ID;
    @Value("${razorpay.key-secret}")
    private String KEY_SECRET;


    private record BookingRequest(long listingId, List<String> selectedSeats) { };
    private record BookingInitiationResponse(UUID bookingId, String razorpayOrderId, double amount, String currency, String message) { }
    private record fetchBookingsResponse(UUID bookingId, 
                                         List<String> selectedSeats,
                                         int totalCost,
                                         String title,
                                         String venue,
                                         LocalDateTime  eventDateTime) {};
    private record BookingStatusResponse(String bookingId, String status, String message) {};
    
    @GetMapping
    public ResponseEntity<?> fetchBookings(@AuthenticationPrincipal Jwt jwt) {
        int userId = Integer.valueOf(jwt.getSubject());
        System.out.println("Fetching bookings for userId: " + userId);
        Iterable<Booking> userTickets = null;
        Collection< fetchBookingsResponse > responseList = new ArrayList<>();

        try {
            userTickets = bookingService.filterBookingsByBuyer(userId);
            for (Booking ticket : userTickets) {
                fetchBookingsResponse response = new fetchBookingsResponse(
                    ticket.getId(),
                    ticket.getBookedSeatNumbers(),
                    (int) ticket.getTotalCost(),
                    ticket.getEvent().getTitle(),
                    ticket.getEvent().getVenue(),
                    ticket.getEvent().getEventDateTime()
                );
                responseList.add(response);
            }
            return new ResponseEntity<Collection<fetchBookingsResponse>>(responseList, HttpStatus.OK);
        } catch (Exception e) {
            return new ResponseEntity<String>("Error fetching bookings: " + e.getMessage(), HttpStatus.NOT_FOUND);
        }
        
    }

    @PostMapping("/create")
    public ResponseEntity<BookingInitiationResponse> buyTickets(@AuthenticationPrincipal Jwt jwt, @RequestBody BookingRequest request) {
        int buyerId = Integer.valueOf(jwt.getSubject());
        BookingInitiationResponse response = null;
        HttpStatusCode statusCode = null;
        Booking pendingBooking = null;
        try {
            System.out.println("calling bookingController!");
            pendingBooking = bookingService.ReserveSeatsAndCreateBooking(buyerId, 
                                                  request.listingId(), 
                                                  request.selectedSeats());

            RazorpayClient razorpay = new RazorpayClient(KEY_ID, KEY_SECRET);
            System.out.println("RazorpayClient instance created: " + razorpay);

            Long amount = (long) (pendingBooking.getTotalCost() * 100); 
            Long subMerchantPayout = amount - getCommissionOnBooking(amount);
            String subMerchantRazorpayId = bookingService.getRazorpayIdFromBooking(pendingBooking);

            JSONObject orderRequest = new JSONObject();
            orderRequest.put("amount", pendingBooking.getTotalCost() * 100);
            orderRequest.put("currency", "INR");
            orderRequest.put("receipt", pendingBooking.getId().toString()); 
            
            orderRequest.put("notes", new JSONObject().put("booking_id", pendingBooking.getId().toString()));

            JSONArray transfersArray = new JSONArray();
            JSONObject hostTransfer = new JSONObject();
            hostTransfer.put("account",subMerchantRazorpayId); 
            hostTransfer.put("amount", subMerchantPayout); 
            hostTransfer.put("currency", "INR");

            transfersArray.put(hostTransfer);
            orderRequest.put("transfers", transfersArray);

            System.out.println("Razorpay Order Payload:\n" + orderRequest.toString(4)); 

            Order order = razorpay.orders.create(orderRequest); 
            System.out.println("Razorpay Order Created Successfully. Order ID: " + order.get("id"));

            pendingBooking.setRazorpayOrderId(order.get("id").toString());
            pendingBooking.setStatus(BookingStatus.PENDING);
            bookingRepo.save(pendingBooking);


            response = new BookingInitiationResponse(
                pendingBooking.getId(),
                order.get("id").toString(),
                pendingBooking.getTotalCost(),
                "INR",
                "Booking created successfully and Razorpay order initiated."
            );
            statusCode = HttpStatus.CREATED;

        } catch (UserNotFoundException | EventNotFoundException | InsufficientSeatException e) {
            System.err.println("Exception during booking creation: " + e.getMessage());
            response = new BookingInitiationResponse(null, null, 0, null, "Failed to create booking: " + e.getMessage());
            statusCode = HttpStatus.BAD_REQUEST;
        } catch (RazorpayException e) {
            System.err.println("Razorpay Exception during order creation: " + e.getMessage());
            response = new BookingInitiationResponse(null, null, 0, null, "Failed to create Razorpay order: " + e.getMessage());
            statusCode = HttpStatus.INTERNAL_SERVER_ERROR;

            if (pendingBooking != null && pendingBooking.getId() != null) { 
                try {
                    bookingService.cancelBooking(pendingBooking.getId().toString()); 
                } catch (Exception es) {
                    System.err.println("Exception during booking cancellation after Razorpay failure: " + es.getMessage());
                    es.printStackTrace();
                }
            }

        } catch (Exception e) {
            System.err.println("General Exception during booking creation: " + e.getMessage());
            e.printStackTrace();
            response = new BookingInitiationResponse(null, null, 0, null, "An unexpected error occurred: " + e.getMessage());
            statusCode = HttpStatus.INTERNAL_SERVER_ERROR;
        }
        return new ResponseEntity<BookingInitiationResponse>(response, statusCode);
    }

    @PostMapping("/verify-payment")
    public ResponseEntity<BackendBookingConfirmation> verifyPaymentAndFinalize(@RequestBody VerifyPaymentPayload payload) {
        System.out.println("Received payment verification request for bookingId: " + payload.getBookingId());
        try {
            String generatedSignature = calculateRFC2104HMAC(payload.getRazorpayOrderId() + "|" + payload.getRazorpayPaymentId(), KEY_SECRET);
            boolean isValidSignature = generatedSignature.equals(payload.getRazorpaySignature());

            if (isValidSignature) {
                System.out.println("Razorpay signature is valid for bookingId: " + payload.getBookingId());
                Booking confirmedBooking = bookingService.confirmBooking(payload.getBookingId(), payload.getRazorpayPaymentId());
                
                BackendBookingConfirmation confirmationResponse = new BackendBookingConfirmation(
                    confirmedBooking.getId(),
                    "Booking confirmed successfully and payment verified.",
                    confirmedBooking.getBookedSeatNumbers(),
                    confirmedBooking.getTotalCost()
                );
                return new ResponseEntity<>(confirmationResponse, HttpStatus.OK);
            } else {
                System.err.println("Invalid Razorpay signature for bookingId: " + payload.getBookingId());
                System.err.println("Expected: " + payload.getRazorpaySignature());
                System.err.println("Generated: " + generatedSignature);
                try {
                    bookingService.cancelBooking(payload.getBookingId());
                     System.out.println("Booking cancelled due to invalid signature for bookingId: " + payload.getBookingId());
                } catch (Exception e) {
                    System.err.println("Error cancelling booking after invalid signature for bookingId: " + payload.getBookingId() + " - " + e.getMessage());
                }
                
                BackendBookingConfirmation errorResponse = new BackendBookingConfirmation(
                    UUID.fromString(payload.getBookingId()),
                    "Payment verification failed: Invalid signature.",
                    payload.getSelectedSeats(), 
                    0 
                );
                return new ResponseEntity<>(errorResponse, HttpStatus.BAD_REQUEST);
            }
        // Catch RazorpayException specifically if any Razorpay related utilities were still used and could throw it.
        // Since we are doing manual HMAC, direct RazorpayException is less likely here unless confirmBooking throws it.
        } catch (Exception e) { // General exception for other issues (e.g., confirmBooking, UUID.fromString)
            System.err.println("General exception during payment verification for bookingId: " + payload.getBookingId() + " - " + e.getMessage());
            e.printStackTrace(); 
             BackendBookingConfirmation errorResponse = new BackendBookingConfirmation(
                UUID.fromString(payload.getBookingId()), // Assuming payload.getBookingId() is always a valid UUID string format
                "Payment verification failed due to an internal server error: " + e.getMessage(),
                payload.getSelectedSeats(),
                0
            );
            return new ResponseEntity<>(errorResponse, HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    private String calculateRFC2104HMAC(String data, String secret) throws java.security.SignatureException {
        String result;
        try {
            // Get an hmac_sha256 key from the raw secret bytes
            SecretKeySpec signingKey = new SecretKeySpec(secret.getBytes(), "HmacSHA256");

            // Get an hmac_sha256 Mac instance and initialize with the signing key
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(signingKey);

            // Compute the hmac on input data bytes
            byte[] rawHmac = mac.doFinal(data.getBytes());

            // Convert raw bytes to Hex
            result = Hex.encodeHexString(rawHmac);

        } catch (Exception e) {
            throw new SignatureException("Failed to generate HMAC : " + e.getMessage());
        }
        return result;
    }


    @GetMapping("/{bookingId}/status") 
    public ResponseEntity<?> getStatus(
        @PathVariable String bookingId
    ) {
        try {
            BookingStatus status = bookingService.getStatus(bookingId);
            return new ResponseEntity<>(new BookingStatusResponse(bookingId, status.toString(), "Booking status fetched successfully"), HttpStatus.OK);
        } catch (Exception e) {
            return new ResponseEntity<>(new BookingStatusResponse(bookingId, null, "Error fetching booking status: " + e.getMessage()), HttpStatus.NOT_FOUND);
        }

    }

    public Long getCommissionOnBooking(Long totalAmountInPaise) {
        if (totalAmountInPaise < 0) {
            throw new IllegalArgumentException("Total amount in paise cannot be negative.");
        }
        double commission = totalAmountInPaise * COMMISSION_RATE;
        return Math.round(commission);
    }
}