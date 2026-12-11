package com.incubyte.ticketbooking.dto.response;

public record AuthResponse(
        String token,
        UserResponse user
) {
}
