package com.incubyte.ticketbooking.entity;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EventTest {

    private Event createSampleEvent(int totalSeats) {
        return new Event(
                "EVT-CONF-01",
                "Spring Craft Conf",
                "Pune Convention Center",
                "Conference",
                LocalDateTime.now().plusDays(10),
                new BigDecimal("499.00"),
                totalSeats
        );
    }

    @Test
    void reserveSeatsDecreasesAvailableSeats() {
        Event event = createSampleEvent(10);

        event.reserveSeats(4);

        assertThat(event.getAvailableSeats()).isEqualTo(6);
    }

    @Test
    void reserveSeatsThrowsWhenInsufficientSeats() {
        Event event = createSampleEvent(3);

        assertThatThrownBy(() -> event.reserveSeats(4))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Not enough available seats");
    }

    @Test
    void releaseSeatsRestoresAvailableSeats() {
        Event event = createSampleEvent(10);
        event.reserveSeats(4);

        event.releaseSeats(2);

        assertThat(event.getAvailableSeats()).isEqualTo(8);
    }

    @Test
    void releaseSeatsThrowsWhenExceedingTotalSeats() {
        Event event = createSampleEvent(5);

        assertThatThrownBy(() -> event.releaseSeats(1))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("exceed total seats");
    }

    @Test
    void addSeatsIncreasesBothTotalAndAvailableSeats() {
        Event event = createSampleEvent(10);
        event.reserveSeats(4);

        event.addSeats(5);

        assertThat(event.getTotalSeats()).isEqualTo(15);
        assertThat(event.getAvailableSeats()).isEqualTo(11);
    }
}
