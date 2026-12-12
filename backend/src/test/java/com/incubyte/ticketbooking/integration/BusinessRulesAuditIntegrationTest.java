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
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class BusinessRulesAuditIntegrationTest {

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
    private String aliceToken;
    private String bobToken;

    @BeforeEach
    void setUp() throws Exception {
        bookingRepository.deleteAll();
        eventRepository.deleteAll();
        userRepository.deleteAll();

        userRepository.save(new User("Admin", "admin@audit.com", passwordEncoder.encode("Pass123!"), Role.ADMIN));
        userRepository.save(new User("Alice", "alice@audit.com", passwordEncoder.encode("Pass123!"), Role.USER));
        userRepository.save(new User("Bob", "bob@audit.com", passwordEncoder.encode("Pass123!"), Role.USER));

        adminToken = login("admin@audit.com", "Pass123!");
        aliceToken = login("alice@audit.com", "Pass123!");
        bobToken = login("bob@audit.com", "Pass123!");
    }

    // Rule 1: Unique Event Code on create and update
    @Test
    void updateEventRejectsAnotherEventsCodeButAllowsRetainingOwnCode() throws Exception {
        Event first = eventRepository.save(new Event(
                "EVT-ONE", "Event One", "Pune", "Tech",
                LocalDateTime.now().plusDays(10), new BigDecimal("300.00"), 50
        ));
        Event second = eventRepository.save(new Event(
                "EVT-TWO", "Event Two", "Mumbai", "Tech",
                LocalDateTime.now().plusDays(12), new BigDecimal("400.00"), 60
        ));

        // Updating second event with first event's code must be rejected (409)
        EventRequest conflictUpdate = new EventRequest(
                "evt-one", "Event Two Renamed", "Mumbai", "Tech",
                LocalDateTime.now().plusDays(12), new BigDecimal("400.00"), 60
        );
        mockMvc.perform(put("/api/events/" + second.getId())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(conflictUpdate)))
                .andExpect(status().isConflict());

        // Updating first event while keeping its own code must succeed (200)
        EventRequest sameCodeUpdate = new EventRequest(
                "EVT-ONE", "Event One Updated", "Pune", "Tech",
                LocalDateTime.now().plusDays(15), new BigDecimal("350.00"), 55
        );
        mockMvc.perform(put("/api/events/" + first.getId())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(sameCodeUpdate)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eventCode").value("EVT-ONE"))
                .andExpect(jsonPath("$.name").value("Event One Updated"));
    }

    // Rule 2: Fractional, null, zero, negative, and single/multiple ticket validation
    @Test
    void bookingRejectsFractionalNullZeroAndNegativeTicketsWithoutChangingSeats() throws Exception {
        Event event = eventRepository.save(new Event(
                "EVT-FRAC", "Validation Event", "Pune", "Workshop",
                LocalDateTime.now().plusDays(8), new BigDecimal("200.00"), 10
        ));

        // Fractional ticket count must be rejected with 400
        mockMvc.perform(post("/api/events/" + event.getId() + "/book")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tickets\": 2.5}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/bookings")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"eventId\": " + event.getId() + ", \"numberOfTickets\": 1.5}"))
                .andExpect(status().isBadRequest());

        // Null / missing ticket count must be rejected with 400
        mockMvc.perform(post("/api/events/" + event.getId() + "/book")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());

        // Zero and negative ticket counts must be rejected with 400
        mockMvc.perform(post("/api/events/" + event.getId() + "/book")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tickets\": 0}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/events/" + event.getId() + "/book")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tickets\": -2}"))
                .andExpect(status().isBadRequest());

        // Seats must remain completely unchanged
        Event refreshed = eventRepository.findById(event.getId()).orElseThrow();
        assertThat(refreshed.getAvailableSeats()).isEqualTo(10);

        // Single ticket booking succeeds (10 -> 9)
        mockMvc.perform(post("/api/events/" + event.getId() + "/book")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tickets\": 1}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.numberOfTickets").value(1))
                .andExpect(jsonPath("$.totalPrice").value(200.00))
                .andExpect(jsonPath("$.status").value("CONFIRMED"));

        assertThat(eventRepository.findById(event.getId()).orElseThrow().getAvailableSeats()).isEqualTo(9);
    }

    // Rule 2: Concurrent HTTP bookings cannot oversell available seats
    @Test
    void concurrentHttpBookingsNeverOversellSeats() throws Exception {
        Event event = eventRepository.save(new Event(
                "EVT-HTTP-CONC", "Concurrent HTTP Show", "Mumbai", "Music",
                LocalDateTime.now().plusDays(9), new BigDecimal("500.00"), 5
        ));

        int threads = 10;
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Integer>> results = new ArrayList<>();

        for (int i = 0; i < threads; i++) {
            String token = (i % 2 == 0) ? aliceToken : bobToken;
            results.add(executor.submit(() -> {
                ready.countDown();
                start.await();
                return mockMvc.perform(post("/api/events/" + event.getId() + "/book")
                                .header("Authorization", "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"tickets\": 1}"))
                        .andReturn()
                        .getResponse()
                        .getStatus();
            }));
        }

        ready.await();
        start.countDown();

        int createdCount = 0;
        int conflictCount = 0;
        for (Future<Integer> future : results) {
            int code = future.get(15, TimeUnit.SECONDS);
            if (code == 201) createdCount++;
            else if (code == 409) conflictCount++;
        }
        executor.shutdown();

        assertThat(createdCount).isEqualTo(5);
        assertThat(conflictCount).isEqualTo(5);
        assertThat(eventRepository.findById(event.getId()).orElseThrow().getAvailableSeats()).isZero();
    }

    // Rule 4: Original booking totalPrice remains unchanged when event price is updated later
    @Test
    void updatingEventTicketPriceDoesNotAlterExistingBookingTotalPrice() throws Exception {
        Event event = eventRepository.save(new Event(
                "EVT-PRICE", "Dynamic Price Event", "Bengaluru", "Conference",
                LocalDateTime.now().plusDays(14), new BigDecimal("500.00"), 50
        ));

        MvcResult bookResult = mockMvc.perform(post("/api/events/" + event.getId() + "/book")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tickets\": 2}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.totalPrice").value(1000.00))
                .andReturn();
        Long bookingId = objectMapper.readTree(bookResult.getResponse().getContentAsString()).get("id").asLong();

        // Admin increases ticket price to 900.00
        EventRequest priceUpdate = new EventRequest(
                "EVT-PRICE", "Dynamic Price Event", "Bengaluru", "Conference",
                event.getEventDateTime(), new BigDecimal("900.00"), 50
        );
        mockMvc.perform(put("/api/events/" + event.getId())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(priceUpdate)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ticketPrice").value(900.00));

        // Original booking retains 1000.00
        Booking original = bookingRepository.findById(bookingId).orElseThrow();
        assertThat(original.getTotalPrice()).isEqualByComparingTo("1000.00");

        mockMvc.perform(get("/api/bookings/me")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].totalPrice").value(1000.00));

        // New booking uses updated 900.00 price
        mockMvc.perform(post("/api/events/" + event.getId() + "/book")
                        .header("Authorization", "Bearer " + bobToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tickets\": 2}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.totalPrice").value(1800.00));
    }

    // Rule 5: Strictly only the user who created a booking can cancel it (even ADMIN cannot cancel another user's booking)
    @Test
    void onlyBookingCreatorCanCancelBookingEvenAdminCannotCancelAnotherUsersBooking() throws Exception {
        Event event = eventRepository.save(new Event(
                "EVT-CANCEL-OWN", "Owner Cancel Only", "Pune", "Music",
                LocalDateTime.now().plusDays(10), new BigDecimal("250.00"), 20
        ));

        MvcResult bookResult = mockMvc.perform(post("/api/events/" + event.getId() + "/book")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tickets\": 3}"))
                .andExpect(status().isCreated())
                .andReturn();
        Long bookingId = objectMapper.readTree(bookResult.getResponse().getContentAsString()).get("id").asLong();

        // Another regular user (Bob) -> 403
        mockMvc.perform(post("/api/bookings/" + bookingId + "/cancel")
                        .header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isForbidden());

        // Another user who is ADMIN -> must also be 403 per Rule 5 ("Only the user who created a booking can cancel it")
        mockMvc.perform(post("/api/bookings/" + bookingId + "/cancel")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isForbidden());

        // Status and seats remain unchanged after failed cancellations
        assertThat(bookingRepository.findById(bookingId).orElseThrow().getStatus()).isEqualTo(BookingStatus.CONFIRMED);
        assertThat(eventRepository.findById(event.getId()).orElseThrow().getAvailableSeats()).isEqualTo(17);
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
