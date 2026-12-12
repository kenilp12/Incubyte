package com.incubyte.ticketbooking.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.incubyte.ticketbooking.dto.request.EventRequest;
import com.incubyte.ticketbooking.dto.request.LoginRequest;
import com.incubyte.ticketbooking.entity.Event;
import com.incubyte.ticketbooking.entity.Role;
import com.incubyte.ticketbooking.entity.User;
import com.incubyte.ticketbooking.repository.BookingRepository;
import com.incubyte.ticketbooking.repository.EventRepository;
import com.incubyte.ticketbooking.repository.UserRepository;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class RoleAndAuthorizationIntegrationTest {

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

    @Value("${app.jwt.secret}")
    private String jwtSecret;

    private User alice;
    private User bob;
    private User admin;
    private String aliceToken;
    private String bobToken;
    private String adminToken;
    private Event upcomingEvent;

    @BeforeEach
    void setUp() throws Exception {
        bookingRepository.deleteAll();
        eventRepository.deleteAll();
        userRepository.deleteAll();

        alice = userRepository.save(new User("Alice", "alice@rbac.com", passwordEncoder.encode("UserPass123!"), Role.USER));
        bob = userRepository.save(new User("Bob", "bob@rbac.com", passwordEncoder.encode("UserPass123!"), Role.USER));
        admin = userRepository.save(new User("Admin", "admin@rbac.com", passwordEncoder.encode("AdminPass123!"), Role.ADMIN));

        aliceToken = login("alice@rbac.com", "UserPass123!");
        bobToken = login("bob@rbac.com", "UserPass123!");
        adminToken = login("admin@rbac.com", "AdminPass123!");

        upcomingEvent = eventRepository.save(new Event(
                "EVT-RBAC-01",
                "Security Audit Conf",
                "Pune",
                "Tech",
                LocalDateTime.now().plusDays(10),
                new BigDecimal("500.00"),
                50
        ));
    }

    @Test
    void publicRegistrationAlwaysAssignsUserRoleAndCannotEscalateToAdmin() throws Exception {
        String maliciousPayload = """
                {
                  "name": "Mallory",
                  "email": "mallory@rbac.com",
                  "password": "StrongPassword123!",
                  "role": "ADMIN"
                }
                """;

        MvcResult regResult = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(maliciousPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.user.role").value("USER"))
                .andExpect(jsonPath("$.user.password").doesNotExist())
                .andReturn();

        User persisted = userRepository.findByEmail("mallory@rbac.com").orElseThrow();
        assertThat(persisted.getRole()).isEqualTo(Role.USER);
        assertThat(passwordEncoder.matches("StrongPassword123!", persisted.getPassword())).isTrue();

        String malloryToken = readToken(regResult);
        mockMvc.perform(post("/api/events")
                        .header("Authorization", "Bearer " + malloryToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(sampleEventRequest("EVT-MALLORY"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void jwtAuthoritiesAreResolvedFromTrustedDatabaseRoleNotForgedTokenClaim() throws Exception {
        // Craft a valid-signature JWT for Alice (who is Role.USER in DB) claiming role=ADMIN
        String forgedRoleToken = Jwts.builder()
                .subject(alice.getEmail())
                .claim("userId", alice.getId())
                .claim("role", "ADMIN")
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 60_000L))
                .signWith(Keys.hmacShaKeyFor(Decoders.BASE64.decode(jwtSecret)))
                .compact();

        mockMvc.perform(post("/api/events")
                        .header("Authorization", "Bearer " + forgedRoleToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(sampleEventRequest("EVT-FORGED"))))
                .andExpect(status().isForbidden());

        // Expired token must receive 401
        String expiredToken = Jwts.builder()
                .subject(admin.getEmail())
                .claim("userId", admin.getId())
                .claim("role", "ADMIN")
                .issuedAt(new Date(System.currentTimeMillis() - 120_000L))
                .expiration(new Date(System.currentTimeMillis() - 60_000L))
                .signWith(Keys.hmacShaKeyFor(Decoders.BASE64.decode(jwtSecret)))
                .compact();

        mockMvc.perform(post("/api/events")
                        .header("Authorization", "Bearer " + expiredToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(sampleEventRequest("EVT-EXPIRED"))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void unauthenticatedRequestsReceive401AcrossAllProtectedEndpoints() throws Exception {
        mockMvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/events/" + upcomingEvent.getId() + "/book")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"tickets\":1}")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/bookings")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"eventId\":" + upcomingEvent.getId() + ",\"numberOfTickets\":1}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/bookings/me")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/bookings/1")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/bookings/1/cancel")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/bookings")).andExpect(status().isUnauthorized());
    }

    @Test
    void enforcesUserBookingOwnershipAndAdminEventManagementBoundaries() throws Exception {
        // USER can view and search events
        mockMvc.perform(get("/api/events").header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/events/search").param("venue", "Pune").header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk());

        // USER can book and view/cancel only own booking
        MvcResult bookResult = mockMvc.perform(post("/api/events/" + upcomingEvent.getId() + "/book")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tickets\":2}"))
                .andExpect(status().isCreated())
                .andReturn();
        Long aliceBookingId = objectMapper.readTree(bookResult.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(get("/api/bookings/me").header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));

        // Another user cannot view or cancel Alice's booking
        mockMvc.perform(get("/api/bookings/" + aliceBookingId).header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/bookings/" + aliceBookingId + "/cancel").header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isForbidden());

        // USER cannot create, update, add seats, delete events, or list all bookings
        mockMvc.perform(post("/api/events")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(sampleEventRequest("EVT-NOPE"))))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/events/" + upcomingEvent.getId())
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(sampleEventRequest("EVT-RBAC-01"))))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/events/" + upcomingEvent.getId() + "/add-seats")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"seats\":10}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/events/" + upcomingEvent.getId())
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/bookings").header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isForbidden());

        // Alice cancels own booking; seats restored
        mockMvc.perform(post("/api/bookings/" + aliceBookingId + "/cancel")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        // ADMIN can view all bookings, create, update, add seats, and delete unbooked event
        mockMvc.perform(get("/api/bookings").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());

        MvcResult createdByAdmin = mockMvc.perform(post("/api/events")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(sampleEventRequest("EVT-ADM-01"))))
                .andExpect(status().isCreated())
                .andReturn();
        Long adminEventId = objectMapper.readTree(createdByAdmin.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(put("/api/events/" + adminEventId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(sampleEventRequest("EVT-ADM-01"))))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/events/" + adminEventId + "/add-seats")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"seats\":25}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalSeats").value(75));
        mockMvc.perform(delete("/api/events/" + adminEventId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());
    }

    private EventRequest sampleEventRequest(String code) {
        return new EventRequest(
                code,
                "RBAC Managed Event",
                "Bengaluru",
                "Conference",
                LocalDateTime.now().plusDays(14),
                new BigDecimal("600.00"),
                50
        );
    }

    private String login(String email, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest(email, password))))
                .andExpect(status().isOk())
                .andReturn();
        return readToken(result);
    }

    private String readToken(MvcResult result) throws Exception {
        JsonNode node = objectMapper.readTree(result.getResponse().getContentAsString());
        return node.get("token").asText();
    }
}
