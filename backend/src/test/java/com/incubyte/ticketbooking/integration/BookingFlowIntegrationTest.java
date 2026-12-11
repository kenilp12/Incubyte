package com.incubyte.ticketbooking.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.incubyte.ticketbooking.dto.request.BookingRequest;
import com.incubyte.ticketbooking.dto.request.EventRequest;
import com.incubyte.ticketbooking.dto.request.LoginRequest;
import com.incubyte.ticketbooking.dto.request.RegisterRequest;
import com.incubyte.ticketbooking.entity.Event;
import com.incubyte.ticketbooking.entity.Role;
import com.incubyte.ticketbooking.entity.User;
import com.incubyte.ticketbooking.exception.InsufficientSeatsException;
import com.incubyte.ticketbooking.repository.BookingRepository;
import com.incubyte.ticketbooking.repository.EventRepository;
import com.incubyte.ticketbooking.repository.UserRepository;
import com.incubyte.ticketbooking.service.BookingService;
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
class BookingFlowIntegrationTest {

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

    @Autowired
    private BookingService bookingService;

    @BeforeEach
    void cleanDatabase() {
        bookingRepository.deleteAll();
        eventRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test
    void fullEndToEndBookingAndCancellationFlow() throws Exception {
        // 1. Seed admin and login to get admin JWT
        userRepository.save(new User("Admin", "admin@test.com", passwordEncoder.encode("Admin123!"), Role.ADMIN));
        MvcResult adminLogin = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest("admin@test.com", "Admin123!"))))
                .andExpect(status().isOk())
                .andReturn();
        String adminToken = readToken(adminLogin);

        // 2. Register regular user and get user JWT
        MvcResult userRegister = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RegisterRequest("Alice", "alice@test.com", "User123!"))))
                .andExpect(status().isCreated())
                .andReturn();
        String userToken = readToken(userRegister);

        // 3. Admin creates an event
        EventRequest eventRequest = new EventRequest(
                "TDD Bootcamp",
                "Intensive testing workshop",
                "Pune",
                LocalDateTime.now().plusDays(10),
                10,
                new BigDecimal("500.00")
        );
        MvcResult createEventResult = mockMvc.perform(post("/api/events")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(eventRequest)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.availableSeats").value(10))
                .andReturn();
        Long eventId = objectMapper.readTree(createEventResult.getResponse().getContentAsString()).get("id").asLong();

        // 4. User books 3 seats
        MvcResult bookingResult = mockMvc.perform(post("/api/bookings")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new BookingRequest(eventId, 3))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.seatsBooked").value(3))
                .andExpect(jsonPath("$.totalAmount").value(1500.00))
                .andReturn();
        Long bookingId = objectMapper.readTree(bookingResult.getResponse().getContentAsString()).get("id").asLong();

        // 5. Verify event available seats decremented to 7
        mockMvc.perform(get("/api/events/" + eventId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availableSeats").value(7));

        // 6. Admin cannot delete event with confirmed booking
        mockMvc.perform(delete("/api/events/" + eventId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isConflict());

        // 7. User cancels booking -> seats restored to 10
        mockMvc.perform(patch("/api/bookings/" + bookingId + "/cancel")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        mockMvc.perform(get("/api/events/" + eventId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availableSeats").value(10));

        // 8. Admin can now delete the event
        mockMvc.perform(delete("/api/events/" + eventId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());
    }

    @Test
    void concurrentBookingsNeverOversellAvailableSeats() throws Exception {
        userRepository.save(new User("Alice", "alice@test.com", passwordEncoder.encode("User123!"), Role.USER));
        Event event = eventRepository.save(new Event(
                "Limited Concert",
                "Small venue",
                "Mumbai",
                LocalDateTime.now().plusDays(12),
                5,
                new BigDecimal("200.00")
        ));

        int totalRequests = 10;
        ExecutorService executor = Executors.newFixedThreadPool(totalRequests);
        CountDownLatch readyLatch = new CountDownLatch(totalRequests);
        CountDownLatch startLatch = new CountDownLatch(1);
        List<Future<Boolean>> futures = new ArrayList<>();

        for (int i = 0; i < totalRequests; i++) {
            futures.add(executor.submit(() -> {
                readyLatch.countDown();
                startLatch.await();
                try {
                    bookingService.createBooking("alice@test.com", new BookingRequest(event.getId(), 1));
                    return true;
                } catch (InsufficientSeatsException ex) {
                    return false;
                }
            }));
        }

        readyLatch.await();
        startLatch.countDown();

        int successes = 0;
        int rejections = 0;
        for (Future<Boolean> future : futures) {
            if (future.get(10, TimeUnit.SECONDS)) {
                successes++;
            } else {
                rejections++;
            }
        }
        executor.shutdown();

        Event updated = eventRepository.findById(event.getId()).orElseThrow();
        assertThat(successes).isEqualTo(5);
        assertThat(rejections).isEqualTo(5);
        assertThat(updated.getAvailableSeats()).isZero();
        assertThat(bookingRepository.findByEventIdOrderByCreatedAtDesc(event.getId())).hasSize(5);
    }

    private String readToken(MvcResult result) throws Exception {
        JsonNode node = objectMapper.readTree(result.getResponse().getContentAsString());
        return node.get("token").asText();
    }
}
