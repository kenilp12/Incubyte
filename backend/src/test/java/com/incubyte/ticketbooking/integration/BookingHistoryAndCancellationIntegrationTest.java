package com.incubyte.ticketbooking.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class BookingHistoryAndCancellationIntegrationTest {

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

    private User alice;
    private User bob;
    private String aliceToken;
    private String bobToken;
    private Event upcomingEvent;

    @BeforeEach
    void setUp() throws Exception {
        bookingRepository.deleteAll();
        eventRepository.deleteAll();
        userRepository.deleteAll();

        alice = userRepository.save(new User("Alice", "alice@example.com", passwordEncoder.encode("Pass123!"), Role.USER));
        bob = userRepository.save(new User("Bob", "bob@example.com", passwordEncoder.encode("Pass123!"), Role.USER));

        aliceToken = login("alice@example.com", "Pass123!");
        bobToken = login("bob@example.com", "Pass123!");

        upcomingEvent = eventRepository.save(new Event(
                "EVT-MUSIC-01",
                "Acoustic Night",
                "Pune",
                "Music",
                LocalDateTime.now().plusDays(10),
                new BigDecimal("400.00"),
                10
        ));
    }

    @Test
    void usersCanSeeOnlyTheirOwnBookingsViaBookingsMe() throws Exception {
        mockMvc.perform(post("/api/events/" + upcomingEvent.getId() + "/book")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tickets\":2}"))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/events/" + upcomingEvent.getId() + "/book")
                        .header("Authorization", "Bearer " + bobToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tickets\":1}"))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/bookings/me")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].userEmail").value("alice@example.com"))
                .andExpect(jsonPath("$[0].numberOfTickets").value(2));

        mockMvc.perform(get("/api/bookings/me")
                        .header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].userEmail").value("bob@example.com"))
                .andExpect(jsonPath("$[0].numberOfTickets").value(1));
    }

    @Test
    void successfulCancellationRestoresSeatsAndKeepsBookingRecord() throws Exception {
        Long bookingId = bookTickets(aliceToken, upcomingEvent.getId(), 3);

        mockMvc.perform(post("/api/bookings/" + bookingId + "/cancel")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        // Booking record is preserved in DB with CANCELLED status
        Booking persisted = bookingRepository.findById(bookingId).orElseThrow();
        assertThat(persisted.getStatus()).isEqualTo(BookingStatus.CANCELLED);

        // Available seats restored back to 10
        Event refreshed = eventRepository.findById(upcomingEvent.getId()).orElseThrow();
        assertThat(refreshed.getAvailableSeats()).isEqualTo(10);
    }

    @Test
    void anotherUserCannotCancelBooking() throws Exception {
        Long aliceBookingId = bookTickets(aliceToken, upcomingEvent.getId(), 2);

        mockMvc.perform(post("/api/bookings/" + aliceBookingId + "/cancel")
                        .header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isForbidden());

        Booking persisted = bookingRepository.findById(aliceBookingId).orElseThrow();
        assertThat(persisted.getStatus()).isEqualTo(BookingStatus.CONFIRMED);

        Event refreshed = eventRepository.findById(upcomingEvent.getId()).orElseThrow();
        assertThat(refreshed.getAvailableSeats()).isEqualTo(8);
    }

    @Test
    void cannotCancelBookingForPastEvent() throws Exception {
        Event pastEvent = eventRepository.save(new Event(
                "EVT-PAST-01",
                "Past Concert",
                "Mumbai",
                "Music",
                LocalDateTime.now().minusDays(1),
                new BigDecimal("300.00"),
                10
        ));
        pastEvent.reserveSeats(2);
        eventRepository.save(pastEvent);
        Booking pastBooking = bookingRepository.save(new Booking(alice, pastEvent, 2, new BigDecimal("600.00")));

        mockMvc.perform(post("/api/bookings/" + pastBooking.getId() + "/cancel")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Cannot cancel booking for a past event"));

        Booking persisted = bookingRepository.findById(pastBooking.getId()).orElseThrow();
        assertThat(persisted.getStatus()).isEqualTo(BookingStatus.CONFIRMED);
    }

    @Test
    void repeatedCancellationIsRejectedAndDoesNotRestoreSeatsTwice() throws Exception {
        Long bookingId = bookTickets(aliceToken, upcomingEvent.getId(), 4);

        mockMvc.perform(post("/api/bookings/" + bookingId + "/cancel")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        mockMvc.perform(post("/api/bookings/" + bookingId + "/cancel")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Booking is already cancelled"));

        Event refreshed = eventRepository.findById(upcomingEvent.getId()).orElseThrow();
        assertThat(refreshed.getAvailableSeats()).isEqualTo(10);
    }

    private Long bookTickets(String token, Long eventId, int tickets) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/events/" + eventId + "/book")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tickets\":" + tickets + "}"))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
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
