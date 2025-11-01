package com.evergreen.bookings.controller;

import java.util.List;
import java.util.stream.Collectors; // Import Collectors

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping; // Import GetMapping
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;

import com.evergreen.bookings.DTO.EventCategory;
import com.evergreen.bookings.DTO.TokenTransfer;
import com.evergreen.bookings.DTO.BusinessType;
import com.evergreen.bookings.entity.Booking; // Import Booking
import com.evergreen.bookings.entity.Event; // Import Event
import com.evergreen.bookings.entity.User;
import com.evergreen.bookings.exception.EventNotFoundException; // Import
import com.evergreen.bookings.exception.PermissionException; // Import
import com.evergreen.bookings.exception.UserNotFoundException;
import com.evergreen.bookings.repository.BusinessDetailsRepo;
import com.evergreen.bookings.repository.UserRepo;
import com.evergreen.bookings.service.BusinessDetailsService;
import com.evergreen.bookings.service.BookingService; // Import BookingService
import com.evergreen.bookings.service.EventService;
import com.evergreen.bookings.service.UserService;
import com.razorpay.RazorpayException;

import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.security.SignatureException;
import jakarta.transaction.Transactional;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    // ... (RegisterRequest, LoginRequest, etc. remain the same) ...
    private record RegisterRequest(String username, 
                                   String password, 
                                   String email,
                                   String phone,
                                   String businessname,
                                   BusinessType businesstype,
                                   String street1,
                                   String street2,
                                   String city,
                                   String state,
                                   String postal_code,
                                   String country,
                                   String ifscCode,
                                   String accountNumber) { };

    private record RegisterResponse(int id, 
                                    int businessDetailsId,
                                    String message) { };

    private record LoginRequest(String username, String password) { };
    private record LoginResponse(String accessToken, String message) { };

    // Modified CreateListingRequest to include elderly seat flag
    private record CreateListingRequest(String title, 
                                  int duration, 
                                  String venue, 
                                  EventCategory category, 
                                  int ticketPrice, 
                                  int rows, 
                                  int seatsPerRow,
                                  String imageUrl,
                                  String description,
                                  List<String> eventDateTime,
                                  boolean reserveForElderly) { }; // Added

    // Modified ListingRequest (for update) to include elderly seat flag
    private record ListingRequest(String title, 
                                  int duration, 
                                  String venue, 
                                  EventCategory category, 
                                  int ticketPrice, 
                                  int rows, 
                                  int seatsPerRow,
                                  String imageUrl,
                                  String description,
                                  String eventDateTime,
                                  boolean reserveForElderly) { }; // Added


    private record CreateListingResponse(List<Long> eventIds, String message) { };
    private record ListingResponse(long eventId, String message) { };

    // DTO for Admin Booking View
    private record AdminBookingViewDTO(
        String id,
        String eventTitle,
        String userName,
        List<String> bookedSeatNumbers,
        int seatCount,
        double totalCost,
        double revenueAfterCommission
    ) {}


    final private static int REFRESH_COOKIE_MAX_AGE_SECONDS = 60 * 60 * 24 * 30; // 30 days

    @Autowired UserService userService;
    @Autowired EventService eventService;
    @Autowired BusinessDetailsService businessDetailsService;
    @Autowired UserRepo userRepo;
    @Autowired BusinessDetailsRepo businessDetailsRepo;
    @Autowired BookingService bookingService; // Inject BookingService


    @Transactional(rollbackOn = { RazorpayException.class, Exception.class })
    @PostMapping("/register")
    public ResponseEntity<RegisterResponse> createNewAdmin(@RequestBody RegisterRequest credentials) {
        // ... (existing code for registration is fine) ...
        RegisterResponse response = null;
        HttpStatusCode statusCode = null;
        User createdUser = null;
        try {
            System.out.println("Creating a new admin with username: " + credentials.username() + ", email: " + credentials.email());

            createdUser = userService.addNewUser(credentials.username(),
                                                 credentials.email(), 
                                                 credentials.password(), 
                                                 true); 
            System.out.println("Created user with ID: " + createdUser.getUserId());

            var businessDetails = businessDetailsService.AddAdminBusinessDetails(credentials.businessname(),
                                                                                 credentials.phone(),
                                                                                 credentials.businesstype(),
                                                                                 credentials.street1(),
                                                                                 credentials.street2(),
                                                                                 credentials.city(),
                                                                                 credentials.state(),
                                                                                 credentials.postal_code(),
                                                                                 credentials.country(),
                                                                                 credentials.ifscCode(),
                                                                                 credentials.accountNumber(),
                                                                                 createdUser);
            System.out.println("Created business details with ID: " + businessDetails.getAdminId());
            
            response = new RegisterResponse(createdUser.getUserId(), businessDetails.getAdminId(),  "Created admin and their businessDetails sucessfully!");
            statusCode = HttpStatus.CREATED;

        } catch (RazorpayException e) {
            System.err.println("RazorpayException occurred: " + e.getMessage());
            response = new RegisterResponse(-1, -1, "Failed to create admin due to Razorpay error: " + e.getMessage());
            statusCode = HttpStatus.INTERNAL_SERVER_ERROR;
        } catch (Exception e) {
            System.err.println("Caught an exception : " + e.getMessage());
            response = new RegisterResponse(-1, -1,  "Registration failed: " + e.getMessage());
            statusCode = HttpStatus.BAD_REQUEST;
        }
        return new ResponseEntity<RegisterResponse>(response, statusCode);
    }   

    @PostMapping("/refresh")
    public ResponseEntity<LoginResponse> refreshAdminToken(@CookieValue(name = "refreshToken", required = true) String refreshTokenValue) {
        // ... (existing code is fine) ...
        LoginResponse responseBody;
        HttpStatusCode statusCode;
        HttpHeaders responseHeaders = new HttpHeaders();
        System.err.println("Received refresh token: " + refreshTokenValue);

        try {
            TokenTransfer newTokens = userService.refreshAuthTokens(refreshTokenValue);

            ResponseCookie newRefreshTokenCookie = ResponseCookie.from("refreshToken", newTokens.refreshToken())
                .httpOnly(true)
                .secure(false) // Should be true in production with HTTPS
                .path("/api") 
                .maxAge(REFRESH_COOKIE_MAX_AGE_SECONDS)
                .sameSite("Lax")
                .build();

            responseHeaders.add(HttpHeaders.SET_COOKIE, newRefreshTokenCookie.toString());
            responseBody = new LoginResponse(newTokens.accessToken(), newTokens.message());
            statusCode = HttpStatus.OK;

        } catch (SignatureException | ExpiredJwtException e) {
            System.err.println("Invalid or expired refresh token: " + e.getMessage());
            ResponseCookie clearCookie = ResponseCookie.from("refreshToken", "")
                .httpOnly(true).secure(false).path("/api").maxAge(0).sameSite("Lax").build();
            responseHeaders.add(HttpHeaders.SET_COOKIE, clearCookie.toString());
            responseBody = new LoginResponse(null, "Invalid or expired refresh token. Please log in again.");
            statusCode = HttpStatus.UNAUTHORIZED;
        } catch (UserNotFoundException e) {
            System.err.println("User not found during refresh: " + e.getMessage());
            ResponseCookie clearCookie = ResponseCookie.from("refreshToken", "")
                .httpOnly(true).secure(false).path("/api").maxAge(0).sameSite("Lax").build();
            responseHeaders.add(HttpHeaders.SET_COOKIE, clearCookie.toString());
            responseBody = new LoginResponse(null, "User not found for refresh. Please log in again.");
            statusCode = HttpStatus.UNAUTHORIZED;
        } catch (Exception e) {
            System.err.println("Error refreshing token: " + e.getMessage());
            e.printStackTrace();
            responseBody = new LoginResponse(null, "Failed to refresh token due to an internal error.");
            statusCode = HttpStatus.INTERNAL_SERVER_ERROR;
        }
        return new ResponseEntity<>(responseBody, responseHeaders, statusCode);
    }

    @PostMapping("/login")
    public ResponseEntity<LoginResponse> LoginAdmin(@RequestBody LoginRequest credentials) {
        // ... (existing code is fine) ...
         LoginResponse responseBody;
        HttpStatusCode statusCode;
        HttpHeaders responseHeaders = new HttpHeaders(); 

        try {
            TokenTransfer tokens = userService.authenticateUser(credentials.username(), credentials.password());
            if (!userService.isUserAdmin(credentials.username())) { // Check if the logging in user is actually an admin
                 return new ResponseEntity<>(new LoginResponse(null, "Access Denied: Not an admin account."), HttpStatus.FORBIDDEN);
            }

            ResponseCookie refreshTokenCookie = ResponseCookie.from("refreshToken", tokens.refreshToken())
                .httpOnly(true).path("/api").maxAge(REFRESH_COOKIE_MAX_AGE_SECONDS).sameSite("Lax").build();
            responseHeaders.add(HttpHeaders.SET_COOKIE, refreshTokenCookie.toString());
            responseBody = new LoginResponse(tokens.accessToken(), tokens.message());
            statusCode = HttpStatus.ACCEPTED;

        } catch (UserNotFoundException e) {
            System.err.println(e.getMessage());
            responseBody = new LoginResponse(null, e.getMessage());
            statusCode = HttpStatus.UNAUTHORIZED;
        }
        return new ResponseEntity<>(responseBody, responseHeaders, statusCode);
    }

    @PostMapping("/logout")
    public ResponseEntity<String> logoutAdmin(@AuthenticationPrincipal Jwt jwt, @CookieValue(name = "refreshToken", required = false) String refreshTokenValue) { // Make cookie optional
        // ... (existing code fine for clearing cookie, server side session is stateless JWT) ...
        HttpHeaders responseHeaders = new HttpHeaders();
        // Clear the refresh token cookie
        ResponseCookie clcCookie = ResponseCookie.from("refreshToken", "")
            .httpOnly(true).secure(false).path("/api").maxAge(0).sameSite("Lax").build();
        responseHeaders.add(HttpHeaders.SET_COOKIE, clcCookie.toString());
        
        // Optionally, could add token to a blacklist if maintaining one, but for JWTs, short expiry is key.
        return new ResponseEntity<>("Logged out successfully!", responseHeaders, HttpStatus.OK);
    }

    // Endpoint for admin to view their own events
    @GetMapping("/events")
    public ResponseEntity<?> getAdminEvents(@AuthenticationPrincipal Jwt jwt) {
        try {
            int adminId = Integer.parseInt(jwt.getSubject());
            List<Event> events = eventService.getAdminEventListings(adminId);
            return ResponseEntity.ok(events);
        } catch (UserNotFoundException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(e.getMessage());
        } catch (NumberFormatException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("Invalid admin ID format in token.");
        }
    }


    @PostMapping("/listing/create")
    public ResponseEntity<CreateListingResponse> createListing(@AuthenticationPrincipal Jwt jwt, 
                                                         @RequestBody CreateListingRequest request) {
        try {
            int userId = Integer.parseInt(jwt.getSubject());
            var user = userRepo.findById(userId)
                               .orElseThrow(() -> new UserNotFoundException("Admin not found with ID: " + userId));

            var businessDetails = businessDetailsRepo.findByUser(user);
            if (businessDetails == null || businessDetails.getIsActivated() == null || !businessDetails.getIsActivated()) {
                return new ResponseEntity<>(new CreateListingResponse(null,
                                                                               "Business details not found or not activated. Please wait for activation or contact support."), 
                                                                               HttpStatus.FORBIDDEN);
            }

            var listings = eventService.addEventListing(request.title(), 
                                                       request.duration(), 
                                                       request.venue(), 
                                                       request.category(), 
                                                       request.ticketPrice(), 
                                                       request.rows(), 
                                                       request.seatsPerRow(),
                                                       request.imageUrl(),
                                                       request.description(),
                                                       request.eventDateTime(),
                                                       user,
                                                       request.reserveForElderly()); // Pass flag
            return new ResponseEntity<>(new CreateListingResponse(listings, "Created Event!"), HttpStatus.CREATED);
        } catch (UserNotFoundException e) {
            return new ResponseEntity<>(new CreateListingResponse(null, e.getMessage()), HttpStatus.NOT_FOUND);
        } catch (IllegalArgumentException e) {
             return new ResponseEntity<>(new CreateListingResponse(null, e.getMessage()), HttpStatus.BAD_REQUEST);
        } catch (Exception e) {
            return new ResponseEntity<>(new CreateListingResponse(null, "An unexpected error occurred: " + e.getMessage()), HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @PutMapping("/listing/edit/{listingId}")
    public ResponseEntity<ListingResponse> modifyListing(@RequestBody ListingRequest request, 
                                                         @PathVariable("listingId") long listingId,
                                                         @AuthenticationPrincipal Jwt jwt) {
        try {
            int adminId = Integer.parseInt(jwt.getSubject());
            var modifiedListing = eventService.modifyEventListing(listingId,
                                                                  request.title(), 
                                                                  request.duration(), 
                                                                  request.venue(), 
                                                                  request.category(), 
                                                                  request.ticketPrice(), 
                                                                  request.rows(), 
                                                                  request.seatsPerRow(),
                                                                  request.imageUrl(),
                                                                  request.description(),
                                                                  request.eventDateTime(),
                                                                  adminId,
                                                                  request.reserveForElderly()); // Pass flag
            return new ResponseEntity<>(new ListingResponse(modifiedListing.getId(), "Listing updated successfully!"), HttpStatus.OK);

        } catch (EventNotFoundException | UserNotFoundException e) {
            return new ResponseEntity<>(new ListingResponse(-1, e.getMessage()), HttpStatus.NOT_FOUND);
        } catch (PermissionException e) {
            return new ResponseEntity<>(new ListingResponse(-1, e.getMessage()), HttpStatus.FORBIDDEN);
        } catch (IllegalArgumentException e) {
             return new ResponseEntity<>(new ListingResponse(-1, e.getMessage()), HttpStatus.BAD_REQUEST);
        } catch (Exception e) {
            System.err.println("Error modifying listing: " + e.getMessage());
            e.printStackTrace();
            return new ResponseEntity<>(new ListingResponse(-1, "An unexpected error occurred during update."), HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @DeleteMapping("/listing/edit/{listingId}") // Path kept for consistency with frontend, though "edit" in delete is odd
    public ResponseEntity<String> deleteListing(@PathVariable("listingId") long listingId, @AuthenticationPrincipal Jwt jwt) {
        try {
            int adminId = Integer.parseInt(jwt.getSubject());
            eventService.removeEventListing(listingId, adminId);
            return new ResponseEntity<>("Event with ID " + listingId + " deleted successfully.", HttpStatus.OK); // Changed to OK from ACCEPTED
        } catch (EventNotFoundException e) {
            return new ResponseEntity<>(e.getMessage(), HttpStatus.NOT_FOUND);
        } catch (PermissionException e) {
            return new ResponseEntity<>(e.getMessage(), HttpStatus.FORBIDDEN);
        } catch (Exception e) {
            System.err.println("Error deleting listing: " + e.getMessage());
            return new ResponseEntity<>("An unexpected error occurred while deleting the event.", HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    // Endpoint for admin to view bookings for their events
    @GetMapping("/bookings/all") // Consider renaming to /bookings or /my-event-bookings
    public ResponseEntity<?> getAdminBookings(@AuthenticationPrincipal Jwt jwt) {
        try {
            int adminId = Integer.parseInt(jwt.getSubject());
            List<Booking> bookings = bookingService.getAdminOwnedBookings(adminId);

            List<AdminBookingViewDTO> responseDTOs = bookings.stream().map(booking -> 
                new AdminBookingViewDTO(
                    booking.getId().toString(),
                    booking.getEvent() != null ? booking.getEvent().getTitle() : "N/A",
                    booking.getUser() != null ? booking.getUser().getUsername() : "N/A",
                    booking.getBookedSeatNumbers(),
                    booking.getSeatCount(),
                    booking.getTotalCost(),
                    bookingService.calculateRevenueAfterCommission(booking.getTotalCost())
                )
            ).collect(Collectors.toList());

            return ResponseEntity.ok(responseDTOs);
        } catch (UserNotFoundException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(e.getMessage());
        } catch (Exception e) {
            System.err.println("Error fetching admin bookings: " + e.getMessage());
            e.printStackTrace();
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Failed to retrieve bookings.");
        }
    }
}