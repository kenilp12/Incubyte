package com.incubyte.ticketbooking.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.incubyte.ticketbooking.dto.request.EventRequest;
import com.incubyte.ticketbooking.dto.request.LoginRequest;
import com.incubyte.ticketbooking.entity.Booking;
import com.incubyte.ticketbooking.entity.BookingStatus;
import com.incubyte.ticketbooking.entity.Event;
import com.incubyte.ticketbooking.entity.Role;
import com.incubyte.ticketbooking.entity.User;
import com.incubyte.ticketbooking.repository.BookingRepository;
import com.incubyte.ticketbooking.repository.EventRepository;
import com.incubyte.ticketbooking.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class EventManagementIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private EventRepository eventRepository;

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private String adminToken;
    private String userToken;

    @BeforeEach
    void setUp() throws Exception {
        bookingRepository.deleteAll();
        eventRepository.deleteAll();
        userRepository.deleteAll();

        userRepository.save(new User("Admin", "admin@events.com", passwordEncoder.encode("Pass123!"), Role.ADMIN));
        userRepository.save(new User("User", "user@events.com", passwordEncoder.encode("Pass123!"), Role.USER));

        adminToken = login("admin@events.com", "Pass123!");
        userToken = login("user@events.com", "Pass123!");
    }

    @Test
    void adminCreatesUpdatesAndDeletesEventWhileUserCanOnlyView() throws Exception {
        EventRequest createRequest = new EventRequest(
                "EVT-2027-CONF",
                "Craftsmanship Conference",
                "Pune",
                "Technology",
                LocalDateTime.now().plusDays(15),
                new BigDecimal("750.00"),
                100
        );

        // Regular user cannot create
        mockMvc.perform(post("/api/events")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createRequest)))
                .andExpect(status().isForbidden());

        // Admin creates event
        MvcResult createResult = mockMvc.perform(post("/api/events")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createRequest)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.eventCode").value("EVT-2027-CONF"))
                .andExpect(jsonPath("$.availableSeats").value(100))
                .andReturn();
        Long eventId = objectMapper.readTree(createResult.getResponse().getContentAsString()).get("id").asLong();

        // Duplicate eventCode rejected
        mockMvc.perform(post("/api/events")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createRequest)))
                .andExpect(status().isConflict());

        // Authenticated user views single event
        mockMvc.perform(get("/api/events/" + eventId)
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Craftsmanship Conference"));

        // Regular user cannot update
        EventRequest updateRequest = new EventRequest(
                "EVT-2027-CONF",
                "Craftsmanship Conference Updated",
                "Mumbai",
                "Technology",
                LocalDateTime.now().plusDays(20),
                new BigDecimal("850.00"),
                120
        );
        mockMvc.perform(put("/api/events/" + eventId)
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateRequest)))
                .andExpect(status().isForbidden());

        // Admin updates event
        mockMvc.perform(put("/api/events/" + eventId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Craftsmanship Conference Updated"))
                .andExpect(jsonPath("$.venue").value("Mumbai"))
                .andExpect(jsonPath("$.totalSeats").value(120));

        // Regular user cannot delete
        mockMvc.perform(delete("/api/events/" + eventId)
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());

        // Admin deletes event
        mockMvc.perform(delete("/api/events/" + eventId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());
    }

    @Test
    void viewingUpcomingEventsExcludesPastEvents() throws Exception {
        eventRepository.save(new Event(
                "EVT-PAST-01",
                "Past Meetup",
                "Pune",
                "Tech",
                LocalDateTime.now().minusDays(2),
                new BigDecimal("100.00"),
                30
        ));
        eventRepository.save(new Event(
                "EVT-FUTURE-01",
                "Upcoming Meetup",
                "Pune",
                "Tech",
                LocalDateTime.now().plusDays(5),
                new BigDecimal("200.00"),
                40
        ));

        mockMvc.perform(get("/api/events")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].eventCode").value("EVT-FUTURE-01"));
    }

    @Test
    void rejectsInvalidPriceAndSeatCounts() throws Exception {
        EventRequest invalid = new EventRequest(
                "EVT-BAD-01",
                "Invalid Event",
                "Pune",
                "Tech",
                LocalDateTime.now().plusDays(5),
                new BigDecimal("-50.00"),
                0
        );

        mockMvc.perform(post("/api/events")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.ticketPrice").exists())
                .andExpect(jsonPath("$.fieldErrors.totalSeats").exists());
    }

    @Test
    void adminAddSeatsUpdatesCapacityWithoutAffectingExistingBookingsAndEnforcesPermissions() throws Exception {
        Event event = eventRepository.save(new Event(
                "EVT-SEATS-01",
                "Seat Expansion Event",
                "Pune",
                "Conference",
                LocalDateTime.now().plusDays(12),
                new BigDecimal("500.00"),
                20
        ));

        // Create an existing booking for 4 seats (16 available remaining)
        mockMvc.perform(post("/api/events/" + event.getId() + "/book")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tickets\":4}"))
                .andExpect(status().isCreated());

        // Unauthenticated and regular USER requests are rejected across all admin event endpoints
        mockMvc.perform(post("/api/events/" + event.getId() + "/add-seats")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"seats\":50}"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/events/" + event.getId() + "/add-seats")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"seats\":50}"))
                .andExpect(status().isForbidden());

        // Invalid values rejected for ADMIN
        mockMvc.perform(post("/api/events/" + event.getId() + "/add-seats")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"seats\":0}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/events/" + event.getId() + "/add-seats")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"seats\":-10}"))
                .andExpect(status().isBadRequest());

        // Missing event returns 404
        mockMvc.perform(post("/api/events/999999/add-seats")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"seats\":50}"))
                .andExpect(status().isNotFound());

        // Admin adds 50 seats -> totalSeats: 20 -> 70, availableSeats: 16 -> 66
        mockMvc.perform(post("/api/events/" + event.getId() + "/add-seats")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"seats\":50}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalSeats").value(70))
                .andExpect(jsonPath("$.availableSeats").value(66));

        // Existing booking remains intact and unchanged
        Booking existingBooking = bookingRepository.findByEventIdOrderByBookingDateTimeDesc(event.getId()).getFirst();
        assertThat(existingBooking.getNumberOfTickets()).isEqualTo(4);
        assertThat(existingBooking.getTotalPrice()).isEqualByComparingTo("2000.00");
        assertThat(existingBooking.getStatus()).isEqualTo(BookingStatus.CONFIRMED);
    }

    @Test
    void unauthenticatedRequestsAreRejectedOnAllAdminEventEndpoints() throws Exception {
        EventRequest request = new EventRequest(
                "EVT-UNAUTH", "Unauth Event", "Pune", "Tech",
                LocalDateTime.now().plusDays(10), new BigDecimal("100.00"), 20
        );

        mockMvc.perform(post("/api/events")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(put("/api/events/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(delete("/api/events/1"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/events/1/add-seats")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"seats\":10}"))
                .andExpect(status().isUnauthorized());
    }

    private String login(String email, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest(email, password))))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode node = objectMapper.readTree(result.getResponse().getContentAsString());
        return node.get("token").asText();
    }
}
