package com.evergreen.bookings.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param; // Import Param
import org.springframework.stereotype.Repository;

import com.evergreen.bookings.DTO.EventCategory;
import com.evergreen.bookings.entity.Event;
import com.evergreen.bookings.entity.User; // Import User

import jakarta.persistence.LockModeType;

@Repository
public interface EventRepo extends JpaRepository<Event, Long>{
    
    List<Event> findByTitle(String title);
    List<Event> findByVenue(String venue);
    List<Event> findByCategory(EventCategory category);
    
    // Changed to find by User object directly for better JPA practice
    List<Event> findByAdmin(User admin); 
    // Keep this if you still need to query by ID sometimes, but prefer using the User object.
    List<Event> findByAdmin_UserId(int adminId); 

    List<Event> findByCategoryAndTicketPriceLessThanAndTotalSeatsGreaterThan(EventCategory category, int ticketPrice, int totalSeats);
    List<Event> findByTitleContainingIgnoreCase(String keyword);
    List<Event> findByEventDateTimeAfter(LocalDateTime eventdateTime);
    List<Event> findByEventDateTimeBetween(LocalDateTime startDateTime, LocalDateTime endDateTime);
    List<Event> findByCategoryAndVenue(EventCategory category, String venue);
    List<Event> findByTicketPriceGreaterThan(int ticketPrice);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT e FROM Event e WHERE e.id = :id")
    Optional<Event> findByIdForUpdate(@Param("id") Long id); // Added @Param for clarity
}