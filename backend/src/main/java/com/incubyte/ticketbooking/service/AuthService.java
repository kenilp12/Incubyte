package com.incubyte.ticketbooking.service;

import com.incubyte.ticketbooking.dto.request.LoginRequest;
import com.incubyte.ticketbooking.dto.request.RegisterRequest;
import com.incubyte.ticketbooking.dto.response.AuthResponse;
import com.incubyte.ticketbooking.dto.response.UserResponse;

public interface AuthService {

    AuthResponse register(RegisterRequest request);

    AuthResponse login(LoginRequest request);

    UserResponse getCurrentUser(String email);
}
