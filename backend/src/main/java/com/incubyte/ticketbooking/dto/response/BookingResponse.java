package com.incubyte.ticketbooking.dto.response;

import com.incubyte.ticketbooking.entity.Booking;
import com.incubyte.ticketbooking.entity.BookingStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;

public record BookingResponse(
        Long id,
        String bookingReference,
        Long eventId,
        String eventTitle,
        String eventVenue,
        LocalDateTime eventDate,
        Long userId,
        String userName,
        String userEmail,
        int seatsBooked,
        BigDecimal totalAmount,
        BookingStatus status,
        Instant createdAt,
        Instant updatedAt
) {
    public static BookingResponse from(Booking booking) {
        return new BookingResponse(
                booking.getId(),
                booking.getBookingReference(),
                booking.getEvent().getId(),
                booking.getEvent().getTitle(),
                booking.getEvent().getVenue(),
                booking.getEvent().getEventDate(),
                booking.getUser().getId(),
                booking.getUser().getName(),
                booking.getUser().getEmail(),
                booking.getSeatsBooked(),
                booking.getTotalAmount(),
                booking.getStatus(),
                booking.getCreatedAt(),
                booking.getUpdatedAt()
        );
    }
}
