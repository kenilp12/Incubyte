package com.incubyte.ticketbooking.dto.response;

import com.incubyte.ticketbooking.entity.Event;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record EventResponse(
        Long id,
        String eventCode,
        String name,
        String venue,
        String category,
        LocalDateTime eventDateTime,
        BigDecimal ticketPrice,
        int totalSeats,
        int availableSeats
) {
    public static EventResponse from(Event event) {
        return new EventResponse(
                event.getId(),
                event.getEventCode(),
                event.getName(),
                event.getVenue(),
                event.getCategory(),
                event.getEventDateTime(),
                event.getTicketPrice(),
                event.getTotalSeats(),
                event.getAvailableSeats()
        );
    }
}
