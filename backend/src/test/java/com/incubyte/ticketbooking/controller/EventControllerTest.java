package com.incubyte.ticketbooking.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.incubyte.ticketbooking.config.SecurityConfig;
import com.incubyte.ticketbooking.dto.request.AddSeatsRequest;
import com.incubyte.ticketbooking.dto.request.BookEventRequest;
import com.incubyte.ticketbooking.dto.request.EventRequest;
import com.incubyte.ticketbooking.dto.response.BookingResponse;
import com.incubyte.ticketbooking.dto.response.EventResponse;
import com.incubyte.ticketbooking.dto.response.PagedResponse;
import com.incubyte.ticketbooking.entity.BookingStatus;
import com.incubyte.ticketbooking.exception.DuplicateResourceException;
import com.incubyte.ticketbooking.exception.ResourceNotFoundException;
import com.incubyte.ticketbooking.security.JwtService;
import com.incubyte.ticketbooking.service.BookingService;
import com.incubyte.ticketbooking.service.EventService;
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
import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(EventController.class)
@Import(SecurityConfig.class)
class EventControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private EventService eventService;

    @MockitoBean
    private BookingService bookingService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private UserDetailsService userDetailsService;

    private EventResponse sampleResponse() {
        return new EventResponse(
                1L,
                "EVT-CRAFT-01",
                "Craft Conf",
                "Pune",
                "Conference",
                LocalDateTime.now().plusDays(10),
                new BigDecimal("499.00"),
                100,
                100
        );
    }

    @Test
    void getEventsIsPubliclyAccessible() throws Exception {
        PagedResponse<EventResponse> paged = new PagedResponse<>(List.of(sampleResponse()), 0, 10, 1, 1, true);
        when(eventService.getEvents(null, 0, 10)).thenReturn(paged);

        mockMvc.perform(get("/api/events"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].name").value("Craft Conf"))
                .andExpect(jsonPath("$.content[0].eventCode").value("EVT-CRAFT-01"));
    }

    @Test
    @WithMockUser(roles = "USER")
    void createEventForbidsRegularUser() throws Exception {
        EventRequest request = new EventRequest(
                "EVT-CRAFT-01", "Craft Conf", "Pune", "Conference",
                LocalDateTime.now().plusDays(5), new BigDecimal("200.00"), 50
        );

        mockMvc.perform(post("/api/events")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void createEventAllowsAdmin() throws Exception {
        EventRequest request = new EventRequest(
                "EVT-CRAFT-01", "Craft Conf", "Pune", "Conference",
                LocalDateTime.now().plusDays(5), new BigDecimal("200.00"), 50
        );
        when(eventService.createEvent(any(EventRequest.class))).thenReturn(sampleResponse());

        mockMvc.perform(post("/api/events")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Craft Conf"));
    }

    @Test
    void searchEventsPassesQueryFiltersToService() throws Exception {
        PagedResponse<EventResponse> paged = new PagedResponse<>(List.of(sampleResponse()), 0, 10, 1, 1, true);
        when(eventService.searchEvents(
                "Craft", "Pune", "Conference", null, null,
                new BigDecimal("100"), new BigDecimal("600"), 0, 10
        )).thenReturn(paged);

        mockMvc.perform(get("/api/events/search")
                        .param("name", "Craft")
                        .param("venue", "Pune")
                        .param("category", "Conference")
                        .param("minPrice", "100")
                        .param("maxPrice", "600"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].eventCode").value("EVT-CRAFT-01"));
    }

    @Test
    @WithMockUser(roles = "USER")
    void getEventByIdAllowsAuthenticatedUser() throws Exception {
        when(eventService.getEventById(1L)).thenReturn(sampleResponse());

        mockMvc.perform(get("/api/events/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Craft Conf"));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void createEventReturns409OnDuplicateEventCode() throws Exception {
        EventRequest request = new EventRequest(
                "EVT-CRAFT-01", "Craft Conf", "Pune", "Conference",
                LocalDateTime.now().plusDays(5), new BigDecimal("200.00"), 50
        );
        when(eventService.createEvent(any(EventRequest.class)))
                .thenThrow(new DuplicateResourceException("An event with code 'EVT-CRAFT-01' already exists"));

        mockMvc.perform(post("/api/events")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void createEventRejectsInvalidPriceAndSeatCount() throws Exception {
        EventRequest invalid = new EventRequest(
                "EVT-BAD", "Bad Event", "Pune", "Tech",
                LocalDateTime.now().plusDays(5), new BigDecimal("-10.00"), 0
        );

        mockMvc.perform(post("/api/events")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.ticketPrice").exists())
                .andExpect(jsonPath("$.fieldErrors.totalSeats").exists());
    }

    @Test
    @WithMockUser(roles = "USER")
    void updateAndDeleteForbidRegularUser() throws Exception {
        EventRequest request = new EventRequest(
                "EVT-CRAFT-01", "Craft Conf", "Pune", "Conference",
                LocalDateTime.now().plusDays(5), new BigDecimal("200.00"), 50
        );

        mockMvc.perform(put("/api/events/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/events/1"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void addSeatsAllowsAdminAndReturnsUpdatedEvent() throws Exception {
        EventResponse updated = new EventResponse(
                1L, "EVT-CRAFT-01", "Craft Conf", "Pune", "Conference",
                LocalDateTime.now().plusDays(10), new BigDecimal("499.00"), 150, 150
        );
        when(eventService.addSeats(1L, 50)).thenReturn(updated);

        mockMvc.perform(post("/api/events/1/add-seats")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AddSeatsRequest(50))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalSeats").value(150))
                .andExpect(jsonPath("$.availableSeats").value(150));
    }

    @Test
    @WithMockUser(roles = "USER")
    void addSeatsForbidsRegularUser() throws Exception {
        mockMvc.perform(post("/api/events/1/add-seats")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AddSeatsRequest(50))))
                .andExpect(status().isForbidden());
    }

    @Test
    void addSeatsRequiresAuthentication() throws Exception {
        mockMvc.perform(post("/api/events/1/add-seats")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AddSeatsRequest(50))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void addSeatsRejectsInvalidValuesAndReturns404WhenMissing() throws Exception {
        mockMvc.perform(post("/api/events/1/add-seats")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AddSeatsRequest(0))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.seats").exists());

        mockMvc.perform(post("/api/events/1/add-seats")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AddSeatsRequest(-5))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.seats").exists());

        when(eventService.addSeats(999L, 10))
                .thenThrow(new ResourceNotFoundException("Event not found with id: 999"));

        mockMvc.perform(post("/api/events/999/add-seats")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AddSeatsRequest(10))))
                .andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void deleteEventReturns204ForAdmin() throws Exception {
        doNothing().when(eventService).deleteEvent(1L);

        mockMvc.perform(delete("/api/events/1"))
                .andExpect(status().isNoContent());
    }

    @Test
    void bookEventRequiresAuthentication() throws Exception {
        mockMvc.perform(post("/api/events/1/book")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new BookEventRequest(2))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(username = "alice@example.com", roles = "USER")
    void bookEventAllowsAuthenticatedUser() throws Exception {
        BookingResponse booking = new BookingResponse(
                1L, 1L, "EVT-CRAFT-01", "Craft Conf", "Pune", "Conference",
                LocalDateTime.now().plusDays(10), 2L, "Alice", "alice@example.com",
                2, new BigDecimal("998.00"), LocalDateTime.now(), BookingStatus.CONFIRMED
        );
        when(bookingService.createBooking(eq("alice@example.com"), any())).thenReturn(booking);

        mockMvc.perform(post("/api/events/1/book")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new BookEventRequest(2))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.numberOfTickets").value(2))
                .andExpect(jsonPath("$.totalPrice").value(998.00))
                .andExpect(jsonPath("$.status").value("CONFIRMED"));
    }

    @Test
    @WithMockUser(username = "alice@example.com", roles = "USER")
    void bookEventValidatesTicketCount() throws Exception {
        mockMvc.perform(post("/api/events/1/book")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new BookEventRequest(0))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.tickets").exists());
    }
}
