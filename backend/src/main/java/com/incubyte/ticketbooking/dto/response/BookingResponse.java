package com.incubyte.ticketbooking.dto.response;

import com.incubyte.ticketbooking.entity.Booking;
import com.incubyte.ticketbooking.entity.BookingStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record BookingResponse(
        Long id,
        Long eventId,
        String eventCode,
        String eventName,
        String eventVenue,
        String eventCategory,
        LocalDateTime eventDateTime,
        Long userId,
        String userName,
        String userEmail,
        int numberOfTickets,
        BigDecimal totalPrice,
        LocalDateTime bookingDateTime,
        BookingStatus status
) {
    public static BookingResponse from(Booking booking) {
        return new BookingResponse(
                booking.getId(),
                booking.getEvent().getId(),
                booking.getEvent().getEventCode(),
                booking.getEvent().getName(),
                booking.getEvent().getVenue(),
                booking.getEvent().getCategory(),
                booking.getEvent().getEventDateTime(),
                booking.getUser().getId(),
                booking.getUser().getName(),
                booking.getUser().getEmail(),
                booking.getNumberOfTickets(),
                booking.getTotalPrice(),
                booking.getBookingDateTime(),
                booking.getStatus()
        );
    }
}
