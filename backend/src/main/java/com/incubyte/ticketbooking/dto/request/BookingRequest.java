package com.incubyte.ticketbooking.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record BookingRequest(
        @NotNull(message = "Event ID is required")
        Long eventId,

        @NotNull(message = "Number of tickets is required")
        @Min(value = 1, message = "At least 1 ticket must be booked")
        @Max(value = 20, message = "Cannot book more than 20 tickets in a single booking")
        Integer numberOfTickets
) {
}
