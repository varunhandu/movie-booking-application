package com.evergreen.bookings.entity;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import com.evergreen.bookings.DTO.EventCategory;
import com.evergreen.bookings.DTO.Seat;
import com.evergreen.bookings.DTO.SeatStatus;
import com.evergreen.bookings.converter.SeatingChartJsonConverter;
import com.fasterxml.jackson.annotation.JsonFormat;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

@Entity
public class Event {
    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    private long id;
    private String title;
    private int duration;
    private String venue;
    private EventCategory category;
    private int ticketPrice;
    private int totalSeats;
    private String imageUrl;
    private String description;

    @JsonFormat(pattern = "dd-MM-yyyy HH:mm:ss")
    private LocalDateTime eventDateTime; 
    
    @Convert(converter = SeatingChartJsonConverter.class)
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private List<List<Seat>> seatingChart;

    @ManyToOne
    @JoinColumn(name="userId", nullable=false, unique=false)
    private User admin;

    public User getAdmin() {
        return admin;
    }
    public void setAdmin(User admin) {
        this.admin = admin;
    }
    public long getId() {
        return id;
    }
    public void setId(long id) {
        this.id = id;
    }
    public String getTitle() {
        return title;
    }
    public void setTitle(String title) {
        this.title = title;
    }
    public int getDuration() {
        return duration;
    }
    public void setDuration(int duration) {
        this.duration = duration;
    }
    public String getVenue() {
        return venue;
    }
    public void setVenue(String venue) {
        this.venue = venue;
    }
    public EventCategory getCategory() {
        return category;
    }
    public void setCategory(EventCategory category) {
        this.category = category;
    }
    public int getTicketPrice() {
        return ticketPrice;
    }
    public void setTicketPrice(int ticketPrice) {
        this.ticketPrice = ticketPrice;
    }
    public int getTotalSeats() {
        return totalSeats;
    }
    public void setTotalSeats(int totalSeats) {
        this.totalSeats = totalSeats;
    }
    public List<List<Seat>> getSeatingChart() {
        return seatingChart;
    }
    public void setSeatingChart(int rows, int seatsPerRow) {
        List<List<Seat>> venueSeating = new ArrayList<>();
        for (int i=0; i < rows; i++) {
            char rowVal = (char) ('A' + i);
            venueSeating.add(new ArrayList<Seat>());
            for (int j=0; j < seatsPerRow; j++) {
                venueSeating.get(i).add(new Seat(rowVal + "" + (j+1), SeatStatus.AVAILABLE));    
            }
        }
        this.seatingChart = venueSeating;
    }

    public String getImageUrl() {
        return imageUrl;
    }

    public void setImageUrl(String imageUrl) {
        this.imageUrl = imageUrl;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public void setSeatingChart(List<List<Seat>> seatingChart) {
        this.seatingChart = seatingChart;
    }

    public LocalDateTime getEventDateTime() {
        return eventDateTime;
    }
    public void setEventDateTime(LocalDateTime eventDateTime) {
        this.eventDateTime = eventDateTime;
    }
}
