package com.evergreen.bookings.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.evergreen.bookings.entity.Booking;
import com.evergreen.bookings.entity.Event;
import com.evergreen.bookings.entity.User;

@Repository
public interface BookingRepo extends JpaRepository<Booking, UUID>{
    
    List<Booking> findByUser(User user);
    Booking findByUserAndEvent(User user, Event event); // This might return multiple if a user books same event multiple times (unlikely with current seat logic)
                                                       // Consider List<Booking> findByUserAndEvent(...) if multiple bookings per user per event are possible.
    Optional<Booking> findById(UUID id);

    List<Booking> findByEvent(Event event); // For checking bookings before event deletion

    // For fetching bookings related to a list of events (e.g., for an admin)
    @Query("SELECT b FROM Booking b WHERE b.event.id IN :eventIds")
    List<Booking> findByEventIds(@Param("eventIds") List<Long> eventIds);

    List<Booking> findByEvent_Admin_UserId(Integer adminId); // Direct query for bookings by event's admin
}