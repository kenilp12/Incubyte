package com.incubyte.ticketbooking.dto.request;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record EventRequest(
        @NotBlank(message = "Event code is required")
        @Size(max = 50, message = "Event code must not exceed 50 characters")
        String eventCode,

        @NotBlank(message = "Event name is required")
        @Size(max = 150, message = "Event name must not exceed 150 characters")
        String name,

        @NotBlank(message = "Venue is required")
        @Size(max = 200, message = "Venue must not exceed 200 characters")
        String venue,

        @NotBlank(message = "Category is required")
        @Size(max = 100, message = "Category must not exceed 100 characters")
        String category,

        @NotNull(message = "Event date and time is required")
        @Future(message = "Event date and time must be in the future")
        LocalDateTime eventDateTime,

        @NotNull(message = "Ticket price is required")
        @DecimalMin(value = "0.00", message = "Ticket price cannot be negative")
        BigDecimal ticketPrice,

        @Min(value = 1, message = "Total seats must be at least 1")
        int totalSeats
) {
}
