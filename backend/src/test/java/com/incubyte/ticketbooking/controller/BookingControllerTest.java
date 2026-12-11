package com.incubyte.ticketbooking.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.incubyte.ticketbooking.config.SecurityConfig;
import com.incubyte.ticketbooking.dto.request.BookingRequest;
import com.incubyte.ticketbooking.dto.response.BookingResponse;
import com.incubyte.ticketbooking.entity.BookingStatus;
import com.incubyte.ticketbooking.security.JwtService;
import com.incubyte.ticketbooking.service.BookingService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(BookingController.class)
@Import(SecurityConfig.class)
class BookingControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private BookingService bookingService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private UserDetailsService userDetailsService;

    private BookingResponse sampleBooking(BookingStatus status) {
        return new BookingResponse(
                1L,
                "BK-1234ABCD",
                10L,
                "Craft Conf",
                "Pune",
                LocalDateTime.now().plusDays(10),
                2L,
                "Alice",
                "alice@example.com",
                2,
                new BigDecimal("500.00"),
                status,
                Instant.now(),
                Instant.now()
        );
    }

    @Test
    void createBookingRequiresAuthentication() throws Exception {
        mockMvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new BookingRequest(10L, 2))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(username = "alice@example.com", roles = "USER")
    void createBookingReturns201WhenValid() throws Exception {
        when(bookingService.createBooking(eq("alice@example.com"), any(BookingRequest.class)))
                .thenReturn(sampleBooking(BookingStatus.CONFIRMED));

        mockMvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new BookingRequest(10L, 2))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.bookingReference").value("BK-1234ABCD"))
                .andExpect(jsonPath("$.status").value("CONFIRMED"));
    }

    @Test
    @WithMockUser(username = "alice@example.com", roles = "USER")
    void createBookingValidatesSeatCount() throws Exception {
        mockMvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new BookingRequest(10L, 0))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.seatsBooked").exists());
    }

    @Test
    @WithMockUser(username = "alice@example.com", roles = "USER")
    void getMyBookingsReturns200() throws Exception {
        when(bookingService.getMyBookings("alice@example.com"))
                .thenReturn(List.of(sampleBooking(BookingStatus.CONFIRMED)));

        mockMvc.perform(get("/api/bookings/my"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].eventTitle").value("Craft Conf"));
    }

    @Test
    @WithMockUser(username = "alice@example.com", roles = "USER")
    void cancelBookingReturns200() throws Exception {
        when(bookingService.cancelBooking(1L, "alice@example.com"))
                .thenReturn(sampleBooking(BookingStatus.CANCELLED));

        mockMvc.perform(patch("/api/bookings/1/cancel"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
    }

    @Test
    @WithMockUser(username = "alice@example.com", roles = "USER")
    void getAllBookingsForbidsRegularUser() throws Exception {
        mockMvc.perform(get("/api/bookings"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "admin@example.com", roles = "ADMIN")
    void getAllBookingsAllowsAdmin() throws Exception {
        when(bookingService.getAllBookings(null))
                .thenReturn(List.of(sampleBooking(BookingStatus.CONFIRMED)));

        mockMvc.perform(get("/api/bookings"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].bookingReference").value("BK-1234ABCD"));
    }
}
