package com.incubyte.ticketbooking.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record AddSeatsRequest(
        @NotNull(message = "Seats count is required")
        @Min(value = 1, message = "Seats to add must be at least 1")
        Integer seats
) {
}
