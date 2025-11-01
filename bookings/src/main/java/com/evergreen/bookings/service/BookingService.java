package com.evergreen.bookings.service;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors; // Import Collectors

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.evergreen.bookings.DTO.BookingStatus;
import com.evergreen.bookings.DTO.Seat;
import com.evergreen.bookings.DTO.SeatStatus;
import com.evergreen.bookings.entity.Booking;
import com.evergreen.bookings.entity.Event; // Import Event
import com.evergreen.bookings.entity.User; // Import User
import com.evergreen.bookings.exception.BookingNotFoundException;
import com.evergreen.bookings.exception.BookingNotPendingException;
import com.evergreen.bookings.exception.EventNotFoundException;
import com.evergreen.bookings.exception.InsufficientSeatException;
import com.evergreen.bookings.exception.SeatStatusException;
import com.evergreen.bookings.exception.UserNotFoundException;
import com.evergreen.bookings.repository.BookingRepo;
import com.evergreen.bookings.repository.EventRepo;
import com.evergreen.bookings.repository.UserRepo;

@Service
public class BookingService {
    @Autowired 
    BookingRepo bookingRepo;
    @Autowired 
    EventRepo eventRepo;
    @Autowired
    UserRepo userRepo;
    @Autowired
    BusinessDetailsService businessDetailsService;

    // Commission rate (e.g., 5%)
    private static final double COMMISSION_RATE = 0.05; 

    public List<Booking> getAllBookings() { // This fetches ALL system bookings
       return bookingRepo.findAll();
    }

    // New method for admin to get bookings only for their events
    @Transactional(readOnly = true)
    public List<Booking> getAdminOwnedBookings(Integer adminId) throws UserNotFoundException {
        User admin = userRepo.findById(adminId)
                             .orElseThrow(() -> new UserNotFoundException("Admin user not found with ID: " + adminId));
        List<Event> adminEvents = eventRepo.findByAdmin(admin);
        if (adminEvents.isEmpty()) {
            return new ArrayList<>(); // No events, so no bookings
        }
        List<Long> adminEventIds = adminEvents.stream().map(Event::getId).collect(Collectors.toList());
        return bookingRepo.findByEventIds(adminEventIds);
    }
    
    // Helper to calculate revenue after commission
    public double calculateRevenueAfterCommission(double totalCost) {
        return totalCost * (1 - COMMISSION_RATE);
    }


    @Transactional(rollbackFor = {
        BookingNotFoundException.class,
        IndexOutOfBoundsException.class,
        SeatStatusException.class,
        UserNotFoundException.class, // Added
        EventNotFoundException.class, // Added
        InsufficientSeatException.class // Added
    })
    public Booking ReserveSeatsAndCreateBooking(Integer userId, Long eventId, List<String> selectedSeats) 
        throws UserNotFoundException, 
               EventNotFoundException, 
            //    BookingNotFoundException, // Not typically thrown during creation
               InsufficientSeatException, 
               SeatStatusException {
        var user = userRepo.findById(userId).orElseThrow(UserNotFoundException::new);
        var event = eventRepo.findByIdForUpdate(eventId).orElseThrow(EventNotFoundException::new); // Use findByIdForUpdate for locking
        
        var seatingChart = event.getSeatingChart();
        int quantity = selectedSeats.size();
        
        // Re-count available seats under lock
        int availableCount = countAvailableSeats(seatingChart);

        if (quantity > availableCount) {
            throw new InsufficientSeatException(availableCount, quantity);
        }

        for (var selectedSeatName : selectedSeats) {
            var coordinates = getSeatCoordinates(selectedSeatName); // Renamed for clarity
            int x = coordinates.get(0);
            int y = coordinates.get(1);
            Seat seat = null;
            try {
                seat = seatingChart.get(x).get(y);
            } catch (IndexOutOfBoundsException e) {
                System.err.println("Error accessing seat " + selectedSeatName + ": " + e.getMessage());
                throw new SeatStatusException("Seat " + selectedSeatName + " does not exist in the chart."); // More specific error
            }         

            if (seat.getStatus() != SeatStatus.AVAILABLE && seat.getStatus() != SeatStatus.ELDERLY_RESERVED) { // Allow booking elderly reserved seats for now
                throw new SeatStatusException(SeatStatus.AVAILABLE, seat.getStatus());
            }
            seat.setStatus(SeatStatus.RESERVED); 
        }

        event.setSeatingChart(seatingChart); // Ensure the modified chart is set back
        eventRepo.save(event); // Releases the lock on event

        Booking pendingBooking = new Booking();
        pendingBooking.setEvent(event);
        pendingBooking.setUser(user);
        pendingBooking.setSeatCount(quantity);
        pendingBooking.setTotalCost(quantity * event.getTicketPrice());
        pendingBooking.setBookedSeatNumbers(selectedSeats);
        pendingBooking.setStatus(BookingStatus.PENDING); // Explicitly set status

        return bookingRepo.save(pendingBooking);
    }

    public BookingStatus getStatus(String bookingId) throws BookingNotFoundException {
        UUID uuid;
        try {
            uuid = UUID.fromString(bookingId);
        } catch (IllegalArgumentException e) {
            throw new BookingNotFoundException("Invalid booking ID format: " + bookingId);
        }
        var booking = bookingRepo.findById(uuid).orElseThrow(() -> new BookingNotFoundException("Booking not found with ID: " + bookingId));
        return booking.getStatus();
    }

    public List<Booking> filterBookingsByBuyer(Integer userId) throws UserNotFoundException {
        var user = userRepo.findById(userId).orElseThrow(() -> new UserNotFoundException("User not found with ID: " + userId));
        return bookingRepo.findByUser(user);
    }

    public Booking findSpecificBooking(Integer userId, Long eventId) throws UserNotFoundException, EventNotFoundException, BookingNotFoundException {
        var user = userRepo.findById(userId).orElseThrow(() -> new UserNotFoundException("User not found with ID: " + userId));
        var event = eventRepo.findById(eventId).orElseThrow(() -> new EventNotFoundException("Event not found with ID: " + eventId));
        // This might need to return List<Booking> or handle multiple results if a user can book the same event multiple times.
        // For now, assuming it returns one or null/throws if not found.
        Booking booking = bookingRepo.findByUserAndEvent(user, event);
        if (booking == null) {
            throw new BookingNotFoundException("Booking not found for user " + userId + " and event " + eventId);
        }
        return booking;
    }

    private List<Integer> getSeatCoordinates(String seatNumber) {
        var coordinates = new ArrayList<Integer>();
        if (seatNumber == null || seatNumber.length() < 2) {
            throw new IllegalArgumentException("Invalid seat number format: " + seatNumber);
        }
        char rowChar = Character.toUpperCase(seatNumber.charAt(0));
        if (rowChar < 'A' || rowChar > 'Z') {
            throw new IllegalArgumentException("Invalid row character in seat number: " + seatNumber);
        }
        coordinates.add(rowChar - 'A');
        
        try {
            int numericCoordinate = Integer.parseInt(seatNumber.substring(1));
            coordinates.add(numericCoordinate - 1);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid column number in seat number: " + seatNumber);
        }
        return coordinates;
    }

    public int countAvailableSeats(List<List<Seat>> seatingChart) {
        int availableCount = 0;
        for (List<Seat> row : seatingChart) {
            for (Seat seat : row) {
                if (seat.getStatus() == SeatStatus.AVAILABLE || seat.getStatus() == SeatStatus.ELDERLY_RESERVED) { // Elderly reserved are also 'available' for booking
                    availableCount++;
                }
            }
        }
        return availableCount;
    }

    @Transactional(rollbackFor = {
        BookingNotFoundException.class,
        IndexOutOfBoundsException.class,
        SeatStatusException.class,
        EventNotFoundException.class, // Added
        BookingNotPendingException.class // Added
    })
    public Booking cancelBooking(String bookingId) 
            throws BookingNotFoundException, 
                   BookingNotPendingException, 
                   EventNotFoundException, 
                   SeatStatusException {

        UUID uuid;
        try {
            uuid = UUID.fromString(bookingId);
        } catch (IllegalArgumentException e) {
            throw new BookingNotFoundException("Invalid booking ID format: " + bookingId);
        }
        var booking = bookingRepo.findById(uuid).orElseThrow(() -> new BookingNotFoundException("Booking not found with ID: " + bookingId));
        
        if (booking.getStatus() != BookingStatus.PENDING) { // Only pending bookings can be cancelled this way
            throw new BookingNotPendingException("Booking is not in PENDING state, cannot cancel. Current state: " + booking.getStatus());
        }
        booking.setStatus(BookingStatus.CANCELLED); // Set to CANCELLED

        var eventID = booking.getEvent().getId();
        var event = eventRepo.findByIdForUpdate(eventID).orElseThrow(() -> new EventNotFoundException("Event not found with ID: " + eventID)); // Lock event
        var seatingChart = event.getSeatingChart();

        for (var selectedSeatName : booking.getBookedSeatNumbers()) {
            var coordinates = getSeatCoordinates(selectedSeatName);
            int x = coordinates.get(0);
            int y = coordinates.get(1);
            Seat seat = seatingChart.get(x).get(y); // Assuming valid coordinates as they were previously reserved
                     
            if (seat.getStatus() != SeatStatus.RESERVED) {
                // This indicates an inconsistency, but for cancellation, we'll proceed to mark as available
                System.err.println("Warning: Seat " + selectedSeatName + " was not in RESERVED state during cancellation. Current state: " + seat.getStatus());
                // throw new SeatStatusException(SeatStatus.RESERVED, seat.getStatus());
            }
            // Check if it was an elderly reserved seat to revert it properly
            // This requires knowing the original state or a convention.
            // For simplicity, let's assume if it becomes available, it's just AVAILABLE.
            // A more complex system might revert it to ELDERLY_RESERVED if it was originally so.
            // For now, just make it AVAILABLE.
            seat.setStatus(SeatStatus.AVAILABLE); 
        }
        event.setSeatingChart(seatingChart);
        eventRepo.save(event); // Release lock
        return bookingRepo.save(booking);
    }

    @Transactional(rollbackFor = {
        BookingNotFoundException.class,
        IndexOutOfBoundsException.class,
        SeatStatusException.class,
        EventNotFoundException.class, // Added
        BookingNotPendingException.class // Added
    })
    public Booking confirmBooking(String bookingId, String paymentId) 
        throws BookingNotFoundException, BookingNotPendingException, EventNotFoundException, SeatStatusException {
        UUID uuid;
        try {
            uuid = UUID.fromString(bookingId);
        } catch (IllegalArgumentException e) {
            throw new BookingNotFoundException("Invalid booking ID format: " + bookingId);
        }
        var booking = bookingRepo.findById(uuid).orElseThrow(() -> new BookingNotFoundException("Booking not found with ID: " + bookingId));
        
        if (booking.getStatus() != BookingStatus.PENDING) {
            throw new BookingNotPendingException("Booking is not in PENDING state for confirmation. Current state: " + booking.getStatus());
        }
        booking.setStatus(BookingStatus.CONFIRMED);
        booking.setRazorpayPaymentId(paymentId);

        var eventID = booking.getEvent().getId();
        var event = eventRepo.findByIdForUpdate(eventID).orElseThrow(() -> new EventNotFoundException("Event not found with ID: " + eventID)); // Lock event
        var seatingChart = event.getSeatingChart();

        for (var selectedSeatName : booking.getBookedSeatNumbers()) {
            var coordinates = getSeatCoordinates(selectedSeatName);
            int x = coordinates.get(0);
            int y = coordinates.get(1);
            Seat seat = seatingChart.get(x).get(y); // Assuming valid coordinates
                    
            if (seat.getStatus() != SeatStatus.RESERVED) {
                 // This is critical. If a seat isn't RESERVED, something went wrong (e.g., double booking attempt, or already cancelled)
                System.err.println("Critical Error: Seat " + selectedSeatName + " was not in RESERVED state during confirmation. Current state: " + seat.getStatus() + ". Booking ID: " + bookingId);
                // Depending on policy, you might throw an error or log and continue. Throwing is safer.
                throw new SeatStatusException(SeatStatus.RESERVED, seat.getStatus());
            }
            seat.setStatus(SeatStatus.BOOKED); 
        }
        event.setSeatingChart(seatingChart);
        eventRepo.save(event); // Release lock
        return bookingRepo.save(booking);
    }

    public String getRazorpayIdFromBooking(Booking booking) throws EventNotFoundException, UserNotFoundException {
        if (booking.getEvent() == null || booking.getEvent().getAdmin() == null) {
            throw new EventNotFoundException("Event or Admin details missing in booking.");
        }
        var adminUser = booking.getEvent().getAdmin();
        return businessDetailsService.getRazorpayId(adminUser); // This now directly gets ID from admin user
    }
}