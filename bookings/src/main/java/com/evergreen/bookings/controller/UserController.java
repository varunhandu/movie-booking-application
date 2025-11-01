package com.evergreen.bookings.controller;

import java.util.ArrayList;
import java.util.Collection;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.evergreen.bookings.DTO.EventCategory;
import com.evergreen.bookings.DTO.TokenTransfer;
import com.evergreen.bookings.entity.Event;
import com.evergreen.bookings.exception.EventNotFoundException;
import com.evergreen.bookings.exception.UserNotFoundException;
import com.evergreen.bookings.service.EventService;
import com.evergreen.bookings.service.UserService;

import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.security.SignatureException;

@RestController
@RequestMapping("/api/user")
public class UserController {
    @Autowired
    private UserService userService;
    @Autowired
    private EventService eventService;

    // ... other records ...
    private record RegisterRequest(String username, String password, String email) { };
    private record RegisterResponse(Integer id, String message) { };
    private record LoginRequest(String username, String password) { };
    private record LoginResponse(String accessToken, String message) {};
    private record UnauthorizedFetchEventResponse(Long id, String title, Integer duration, String venue, EventCategory category, String imageUrl, String description) { };


    final private static int REFRESH_COOKIE_MAX_AGE_SECONDS = 60 * 60 * 24 * 30; // 30 days


    @GetMapping("/events")
    public ResponseEntity<Collection <UnauthorizedFetchEventResponse>> fetchAllEvents() {
        var fetchedEvents = eventService.getEventListings();
        Collection<UnauthorizedFetchEventResponse> eventList = new ArrayList<>();
        for (var event : fetchedEvents) {
            var responseEvent = new UnauthorizedFetchEventResponse(event.getId(), event.getTitle(), event.getDuration(), event.getVenue(), event.getCategory(), event.getImageUrl(), event.getDescription());
            eventList.add(responseEvent);
        }
        return new ResponseEntity<>(eventList, HttpStatus.OK);
    }

    @GetMapping("/event/{eventId}")
    public ResponseEntity<Event> fetchEventById(@PathVariable("eventId") Long eventId) {
        try {
            Event selectedEvent = eventService.getSpecificEvent(eventId);
            return ResponseEntity.ok(selectedEvent); // Use ResponseEntity.ok() for 200 OK
        } catch (EventNotFoundException e) {
            System.err.println("Event not found for ID " + eventId + ": " + e.getMessage());
            // Use ResponseEntity.notFound().build() for 404 when body is empty
            return ResponseEntity.notFound().build();
        } catch (IllegalArgumentException e) {
            System.err.println("Illegal argument for event ID " + eventId + ": " + e.getMessage());
            // Use ResponseEntity.badRequest().build() for 400 when body is empty
            // Or ResponseEntity.badRequest().body("Error message") if you want to send a message
            return ResponseEntity.badRequest().build();
        }
    }

    @PostMapping("/register")
    public ResponseEntity<RegisterResponse> createNewCustomer(@RequestBody RegisterRequest credentials) {
        RegisterResponse response = null;
        try {
            var createdUser = userService.addNewUser(credentials.username(), credentials.email(), credentials.password(), false);
            response = new RegisterResponse(createdUser.getUserId(), "Created a user sucessfully!");
            // Use static factory method for CREATED status
            return ResponseEntity.status(HttpStatus.CREATED).body(response);
        } catch (Exception e) {
            System.err.println("Caught an exception : " + e.getMessage());
            response = new RegisterResponse(-1, e.getMessage());
            // Use static factory method for BAD_REQUEST status
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
        }
        // The lines below are now unreachable due to returns in try/catch, which is good.
        // return new ResponseEntity<RegisterResponse>(response, statusCode);
    }

    @PostMapping("/logout")
    public ResponseEntity<String> logoutUser(@CookieValue(name = "refreshToken", required = false) String refreshTokenValue) {
        HttpHeaders responseHeaders = new HttpHeaders();

        ResponseCookie clcCookie = ResponseCookie.from("refreshToken", "")
            .httpOnly(true)
            .secure(false)
            .path("/api")
            .maxAge(0)
            .sameSite("Lax")
            .build();

        responseHeaders.add(HttpHeaders.SET_COOKIE, clcCookie.toString());
        // Use static factory method for OK status with headers
        return ResponseEntity.ok().headers(responseHeaders).body("Logged out successfully!");
    }

    @PostMapping("/login")
    public ResponseEntity<LoginResponse> loginCustomer(@RequestBody LoginRequest credentials) {
        LoginResponse responseBody;
        // HttpStatusCode statusCode; // No longer needed if using static methods
        HttpHeaders responseHeaders = new HttpHeaders();

        try {
            TokenTransfer tokens = userService.authenticateUser(credentials.username(), credentials.password());

            ResponseCookie refreshTokenCookie = ResponseCookie.from("refreshToken", tokens.refreshToken())
                .httpOnly(true)
                .path("/api")
                .maxAge(REFRESH_COOKIE_MAX_AGE_SECONDS)
                .sameSite("Lax")
                .build();

            responseHeaders.add(HttpHeaders.SET_COOKIE, refreshTokenCookie.toString());

            responseBody = new LoginResponse(tokens.accessToken(), tokens.message());
            // Use static factory method for ACCEPTED status with headers and body
            return ResponseEntity.status(HttpStatus.ACCEPTED).headers(responseHeaders).body(responseBody);

        } catch (UserNotFoundException e) {
            System.err.println(e.getMessage());
            responseBody = new LoginResponse(null, e.getMessage());
            // Use static factory method for UNAUTHORIZED status with body (headers are not typically needed for error here)
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(responseBody);
        }
        // The lines below are now unreachable
        // return new ResponseEntity<>(responseBody, responseHeaders, statusCode);
    }

    @PostMapping("/refresh")
    public ResponseEntity<LoginResponse> refreshToken(@CookieValue(name = "refreshToken", required = true) String refreshTokenValue) {
        LoginResponse responseBody;
        // HttpStatusCode statusCode; // No longer needed
        HttpHeaders responseHeaders = new HttpHeaders();
        System.err.println("Received refresh token: " + refreshTokenValue);

        try {
            TokenTransfer newTokens = userService.refreshAuthTokens(refreshTokenValue);

            ResponseCookie newRefreshTokenCookie = ResponseCookie.from("refreshToken", newTokens.refreshToken())
                .httpOnly(true)
                .secure(false) // TODO: Set to true in production with HTTPS
                .path("/api")
                .maxAge(REFRESH_COOKIE_MAX_AGE_SECONDS)
                .sameSite("Lax")
                .build();

            responseHeaders.add(HttpHeaders.SET_COOKIE, newRefreshTokenCookie.toString());

            responseBody = new LoginResponse(newTokens.accessToken(), newTokens.message());
            return ResponseEntity.ok().headers(responseHeaders).body(responseBody);

        } catch (SignatureException | ExpiredJwtException e) {
            System.err.println("Invalid or expired refresh token: " + e.getMessage());
            ResponseCookie clearCookie = ResponseCookie.from("refreshToken", "")
                .httpOnly(true).secure(false).path("/api").maxAge(0).sameSite("Lax").build();
            responseHeaders.add(HttpHeaders.SET_COOKIE, clearCookie.toString());

            responseBody = new LoginResponse(null, "Invalid or expired refresh token. Please log in again.");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).headers(responseHeaders).body(responseBody);
        } catch (UserNotFoundException e) {
            System.err.println("User not found during refresh: " + e.getMessage());
            ResponseCookie clearCookie = ResponseCookie.from("refreshToken", "")
                .httpOnly(true).secure(false).path("/api").maxAge(0).sameSite("Lax").build();
            responseHeaders.add(HttpHeaders.SET_COOKIE, clearCookie.toString());

            responseBody = new LoginResponse(null, "User not found for refresh. Please log in again.");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).headers(responseHeaders).body(responseBody);
        } catch (Exception e) {
            System.err.println("Error refreshing token: " + e.getMessage());
            e.printStackTrace();
            responseBody = new LoginResponse(null, "Failed to refresh token due to an internal error.");
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(responseBody);
        }
        // The lines below are now unreachable
        // return new ResponseEntity<>(responseBody, responseHeaders, statusCode);
    }
}