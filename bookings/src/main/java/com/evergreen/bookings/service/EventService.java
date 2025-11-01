package com.evergreen.bookings.service;

import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional; // Import Transactional

import com.evergreen.bookings.DTO.EventCategory;
import com.evergreen.bookings.DTO.SeatStatus; // For elderly seats
import com.evergreen.bookings.entity.Booking; // For checking bookings
import com.evergreen.bookings.entity.Event;
import com.evergreen.bookings.entity.User;
import com.evergreen.bookings.exception.EventNotFoundException;
import com.evergreen.bookings.exception.PermissionException;
import com.evergreen.bookings.exception.UserNotFoundException;
import com.evergreen.bookings.repository.BookingRepo; // Import BookingRepo
import com.evergreen.bookings.repository.EventRepo;
import com.evergreen.bookings.repository.UserRepo; // Import UserRepo

@Service
public class EventService {
    @Autowired
    EventRepo eventRepo;  
    @Autowired
    BookingRepo bookingRepo; // Inject BookingRepo
    @Autowired
    UserRepo userRepo; // Inject UserRepo

    // Number of seats to reserve for elderly by default per event
    private static final int DEFAULT_ELDERLY_SEATS_COUNT = 2; // Example: Reserve first 2 seats of first row
    
    public List<Event> getEventListings() {
        return eventRepo.findAll();
    }

    // New method for admin to get only their events
    @Transactional(readOnly = true)
    public List<Event> getAdminEventListings(Integer adminId) throws UserNotFoundException {
        User admin = userRepo.findById(adminId)
                             .orElseThrow(() -> new UserNotFoundException("Admin user not found with ID: " + adminId));
        return eventRepo.findByAdmin(admin);
    }

    public Event getSpecificEvent(Long eventId) throws EventNotFoundException { // Changed to throw EventNotFoundException
        return eventRepo.findById(eventId)
                        .orElseThrow(() -> new EventNotFoundException("Event not found with ID: " + eventId));
    }

    @Transactional // Make it transactional
    public List< Long > addEventListing(String title, 
                                 int duration, 
                                 String venue, 
                                 EventCategory category, 
                                 int ticketPrice, 
                                 int rows, 
                                 int seatsPerRow,
                                 String imageUrl,
                                 String description,
                                 List<String> eventDateTimes,
                                 User admin,
                                 boolean reserveForElderly) { // Added flag for elderly seats

        
        List< Long > eventIds = new ArrayList<>();

        for (String eventDateTimeStr : eventDateTimes) {
            var event = new Event();
            event.setTitle(title);
            event.setDuration(duration);
            event.setVenue(venue);
            event.setCategory(category);
            event.setTicketPrice(ticketPrice);
            event.setTotalSeats(rows * seatsPerRow);
            
            // Initialize seating chart
            event.setSeatingChart(rows, seatsPerRow); // This initializes all as AVAILABLE

            // Reserve seats for elderly if requested and possible
            if (reserveForElderly && rows > 0 && seatsPerRow > 0) {
                int seatsToReserve = Math.min(DEFAULT_ELDERLY_SEATS_COUNT, seatsPerRow);
                for (int i = 0; i < seatsToReserve; i++) {
                    if (!event.getSeatingChart().isEmpty() && !event.getSeatingChart().get(0).isEmpty()) {
                         event.getSeatingChart().get(0).get(i).setStatus(SeatStatus.ELDERLY_RESERVED); // Use new status
                    }
                }
            }
            
            event.setImageUrl(imageUrl);
            event.setDescription(description);
            try {
                LocalDateTime dateTime = LocalDateTime.parse(eventDateTimeStr); // Assuming ISO format like "2023-10-26T10:15:30"
                event.setEventDateTime(dateTime);
            } catch (DateTimeParseException e) {
                throw new IllegalArgumentException("Invalid event date and time format for: " + eventDateTimeStr + ". Expected ISO format (e.g., YYYY-MM-DDTHH:MM:SS)", e);
            }
            event.setAdmin(admin);

            if (event.getAdmin() == null) {
                throw new IllegalArgumentException("Admin cannot be null.");
            }
            if (event.getEventDateTime().isBefore(LocalDateTime.now().minusMinutes(1))) { // Allow a small buffer for current time
                throw new IllegalArgumentException("Event date and time cannot be in the past.");
            }
            if (event.getTotalSeats() <= 0) {
                throw new IllegalArgumentException("Total seats must be greater than zero.");
            }
            if (event.getTicketPrice() < 0) { // Allow 0 for free events
                throw new IllegalArgumentException("Ticket price cannot be negative.");
            }
            if (event.getVenue() == null || event.getVenue().trim().isEmpty()) {
                throw new IllegalArgumentException("Venue cannot be empty.");
            }
            if (event.getTitle() == null || event.getTitle().trim().isEmpty()) {
                throw new IllegalArgumentException("Event title cannot be empty.");
            }
            if (event.getCategory() == null) {
                throw new IllegalArgumentException("Event category cannot be null.");
            }
            if (eventDateTimeStr == null || eventDateTimeStr.trim().isEmpty()) {
                throw new IllegalArgumentException("Event date and time cannot be empty.");
            }
            eventRepo.save(event);
            eventIds.add(event.getId());
        }
        return eventIds;
    }

    @Transactional // Make it transactional
    public Event modifyEventListing(Long eventId, 
                                    String updatedTitle, 
                                    int updatedDuration, 
                                    String updatedVenue, 
                                    EventCategory updatedCategory, 
                                    int updatedTicketPrice, 
                                    int updatedRows, 
                                    int updatedSeatsPerRow, 
                                    String updatedImageUrl, 
                                    String updatedDescription, 
                                    String updatedEventDateTimeStr,
                                    int adminId,
                                    boolean reserveForElderly) // Added flag for elderly seats
        throws EventNotFoundException, UserNotFoundException, PermissionException {
        
        Event event = eventRepo.findById(eventId)
                               .orElseThrow(() -> new EventNotFoundException("Event not found with ID: " + eventId));

        if (event.getAdmin().getUserId() != adminId) {
            throw new PermissionException("Admin does not have permission to modify this event.");
        }

        // Check if event has bookings if seating structure changes
        List<Booking> bookingsForEvent = bookingRepo.findByEvent(event);
        boolean hasBookings = bookingsForEvent != null && !bookingsForEvent.isEmpty();

        if (hasBookings && (event.getTotalSeats() != (updatedRows * updatedSeatsPerRow) || 
                           !event.getSeatingChart().get(0).get(0).getSeatName().startsWith(generateSeatName(0,0)) )) { // Basic check if seat names would change
             // A more robust check would compare actual seat structures, but this is a start
            throw new PermissionException("Cannot significantly change seating structure (rows/seats per row) for an event that already has bookings.");
        }


        event.setTitle(updatedTitle);
        event.setDuration(updatedDuration);
        event.setVenue(updatedVenue);
        event.setCategory(updatedCategory);
        event.setTicketPrice(updatedTicketPrice);
        
        // Only re-initialize seating chart if dimensions change AND no bookings
        if (!hasBookings && (event.getTotalSeats() != (updatedRows * updatedSeatsPerRow))) {
            event.setTotalSeats(updatedRows * updatedSeatsPerRow);
            event.setSeatingChart(updatedRows, updatedSeatsPerRow); // Re-initializes
             // Re-apply elderly seats if requested
            if (reserveForElderly && updatedRows > 0 && updatedSeatsPerRow > 0) {
                int seatsToReserve = Math.min(DEFAULT_ELDERLY_SEATS_COUNT, updatedSeatsPerRow);
                for (int i = 0; i < seatsToReserve; i++) {
                     if (!event.getSeatingChart().isEmpty() && !event.getSeatingChart().get(0).isEmpty()) {
                        event.getSeatingChart().get(0).get(i).setStatus(SeatStatus.ELDERLY_RESERVED);
                    }
                }
            }
        } else if (event.getTotalSeats() != (updatedRows * updatedSeatsPerRow)) {
            // If dimensions change but has bookings, we've already thrown an error.
            // If not changing, do nothing to seating chart to preserve booked statuses.
        }


        event.setImageUrl(updatedImageUrl);
        event.setDescription(updatedDescription);
        
        try {
            LocalDateTime dateTime = LocalDateTime.parse(updatedEventDateTimeStr);
            event.setEventDateTime(dateTime);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Invalid event date and time format for: " + updatedEventDateTimeStr + ". Expected ISO format (e.g., YYYY-MM-DDTHH:MM:SS)", e);
        }
        
        // Validations (copied from addEvent, should be refactored into a common validation method ideally)
        if (event.getEventDateTime().isBefore(LocalDateTime.now().minusMinutes(1))) {
            throw new IllegalArgumentException("Event date and time cannot be in the past.");
        }
         if (event.getTotalSeats() <= 0 && (updatedRows * updatedSeatsPerRow <=0)) { // Check against new values if they are changing
            throw new IllegalArgumentException("Total seats must be greater than zero.");
        }
        if (event.getTicketPrice() < 0) {
            throw new IllegalArgumentException("Ticket price cannot be negative.");
        }
        // ... other validations
        
        return eventRepo.save(event);
    }
     private String generateSeatName(int rowIndex, int colIndex) {
        return String.valueOf((char) ('A' + rowIndex)) + (colIndex + 1);
    }


    @Transactional // Make it transactional
    public void removeEventListing(Long eventId, Integer adminId) throws EventNotFoundException, PermissionException {
        Event event = eventRepo.findById(eventId)
                               .orElseThrow(() -> new EventNotFoundException("Event not found with ID: " + eventId));
        
        if (event.getAdmin().getUserId() != adminId) {
            throw new PermissionException("Admin does not have permission to delete this event.");
        }

        List<Booking> bookingsForEvent = bookingRepo.findByEvent(event);
        if (bookingsForEvent != null && !bookingsForEvent.isEmpty()) {
            throw new PermissionException("Cannot delete event: This event has " + bookingsForEvent.size() + " existing booking(s). Please manage bookings first.");
        }
        eventRepo.delete(event);
    }
}