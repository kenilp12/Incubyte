package com.incubyte.ticketbooking.integration;

import com.incubyte.ticketbooking.entity.Event;
import com.incubyte.ticketbooking.repository.BookingRepository;
import com.incubyte.ticketbooking.repository.EventRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class EventSearchIntegrationTest {

    private static final DateTimeFormatter ISO = DateTimeFormatter.ISO_LOCAL_DATE_TIME;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EventRepository eventRepository;

    @Autowired
    private BookingRepository bookingRepository;

    private LocalDateTime baseTime;

    @BeforeEach
    void setUp() {
        bookingRepository.deleteAll();
        eventRepository.deleteAll();

        baseTime = LocalDateTime.now().withNano(0);

        eventRepository.saveAll(List.of(
                new Event(
                        "EVT-PAST",
                        "Past Spring Conference",
                        "Pune",
                        "Technology",
                        baseTime.minusDays(3),
                        new BigDecimal("500.00"),
                        100
                ),
                new Event(
                        "EVT-SPRING",
                        "Spring Boot Summit",
                        "Pune Convention Center",
                        "Technology",
                        baseTime.plusDays(10),
                        new BigDecimal("600.00"),
                        120
                ),
                new Event(
                        "EVT-JAZZ",
                        "Midnight Jazz Live",
                        "Mumbai Arena",
                        "Music",
                        baseTime.plusDays(20),
                        new BigDecimal("1200.00"),
                        80
                ),
                new Event(
                        "EVT-WORKSHOP",
                        "Clean Code Workshop",
                        "Bengaluru Tech Park",
                        "Workshop",
                        baseTime.plusDays(30),
                        new BigDecimal("300.00"),
                        40
                )
        ));
    }

    @Test
    void searchWithNoParamsReturnsAllUpcomingEvents() throws Exception {
        mockMvc.perform(get("/api/events/search"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(3));
    }

    @Test
    void searchByNameVenueAndCategoryExcludesPastEvents() throws Exception {
        mockMvc.perform(get("/api/events/search").param("name", "spring"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].eventCode").value("EVT-SPRING"));

        mockMvc.perform(get("/api/events/search").param("venue", "mumbai"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].eventCode").value("EVT-JAZZ"));

        mockMvc.perform(get("/api/events/search").param("category", "workshop"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].eventCode").value("EVT-WORKSHOP"));
    }

    @Test
    void searchByDateRangeAndPriceRange() throws Exception {
        mockMvc.perform(get("/api/events/search")
                        .param("startDate", baseTime.plusDays(5).format(ISO))
                        .param("endDate", baseTime.plusDays(25).format(ISO))
                        .param("minPrice", "500")
                        .param("maxPrice", "1000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].eventCode").value("EVT-SPRING"));
    }

    @Test
    void searchReturnsEmptyPageWhenNoEventsMatch() throws Exception {
        mockMvc.perform(get("/api/events/search")
                        .param("category", "Sports")
                        .param("minPrice", "5000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0))
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void searchRejectsInvalidDateRange() throws Exception {
        mockMvc.perform(get("/api/events/search")
                        .param("startDate", baseTime.plusDays(20).format(ISO))
                        .param("endDate", baseTime.plusDays(10).format(ISO)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("startDate must be before or equal to endDate"));
    }

    @Test
    void searchRejectsInvalidPriceRange() throws Exception {
        mockMvc.perform(get("/api/events/search")
                        .param("minPrice", "1000")
                        .param("maxPrice", "200"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("minPrice cannot be greater than maxPrice"));

        mockMvc.perform(get("/api/events/search")
                        .param("minPrice", "-10"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("minPrice cannot be negative"));
    }
}
