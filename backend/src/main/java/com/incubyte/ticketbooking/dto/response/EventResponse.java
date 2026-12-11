package com.incubyte.ticketbooking.dto.response;

import com.incubyte.ticketbooking.entity.Event;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;

public record EventResponse(
        Long id,
        String title,
        String description,
        String venue,
        LocalDateTime eventDate,
        int totalSeats,
        int availableSeats,
        BigDecimal price,
        Instant createdAt,
        Instant updatedAt
) {
    public static EventResponse from(Event event) {
        return new EventResponse(
                event.getId(),
                event.getTitle(),
                event.getDescription(),
                event.getVenue(),
                event.getEventDate(),
                event.getTotalSeats(),
                event.getAvailableSeats(),
                event.getPrice(),
                event.getCreatedAt(),
                event.getUpdatedAt()
        );
    }
}
