package com.incubyte.ticketbooking.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.incubyte.ticketbooking.config.SecurityConfig;
import com.incubyte.ticketbooking.dto.request.EventRequest;
import com.incubyte.ticketbooking.dto.response.EventResponse;
import com.incubyte.ticketbooking.dto.response.PagedResponse;
import com.incubyte.ticketbooking.security.JwtService;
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
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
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
    private JwtService jwtService;

    @MockitoBean
    private UserDetailsService userDetailsService;

    private EventResponse sampleResponse() {
        return new EventResponse(
                1L,
                "Craft Conf",
                "Engineering talk",
                "Pune",
                LocalDateTime.now().plusDays(10),
                100,
                100,
                new BigDecimal("499.00"),
                Instant.now(),
                Instant.now()
        );
    }

    @Test
    void getEventsIsPubliclyAccessible() throws Exception {
        PagedResponse<EventResponse> paged = new PagedResponse<>(List.of(sampleResponse()), 0, 10, 1, 1, true);
        when(eventService.getEvents(null, 0, 10)).thenReturn(paged);

        mockMvc.perform(get("/api/events"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].title").value("Craft Conf"));
    }

    @Test
    @WithMockUser(roles = "USER")
    void createEventForbidsRegularUser() throws Exception {
        EventRequest request = new EventRequest(
                "Craft Conf", "Desc", "Pune", LocalDateTime.now().plusDays(5), 50, new BigDecimal("200.00")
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
                "Craft Conf", "Desc", "Pune", LocalDateTime.now().plusDays(5), 50, new BigDecimal("200.00")
        );
        when(eventService.createEvent(any(EventRequest.class))).thenReturn(sampleResponse());

        mockMvc.perform(post("/api/events")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Craft Conf"));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void deleteEventReturns204ForAdmin() throws Exception {
        doNothing().when(eventService).deleteEvent(1L);

        mockMvc.perform(delete("/api/events/1"))
                .andExpect(status().isNoContent());
    }
}
