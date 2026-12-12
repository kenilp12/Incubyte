package com.incubyte.ticketbooking.service.impl;

import com.incubyte.ticketbooking.dto.request.EventRequest;
import com.incubyte.ticketbooking.dto.response.EventResponse;
import com.incubyte.ticketbooking.dto.response.PagedResponse;
import com.incubyte.ticketbooking.entity.BookingStatus;
import com.incubyte.ticketbooking.entity.Event;
import com.incubyte.ticketbooking.exception.BadRequestException;
import com.incubyte.ticketbooking.exception.DuplicateResourceException;
import com.incubyte.ticketbooking.exception.ResourceNotFoundException;
import com.incubyte.ticketbooking.repository.BookingRepository;
import com.incubyte.ticketbooking.repository.EventRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EventServiceImplTest {

    private static final Clock FIXED_CLOCK = Clock.fixed(Instant.parse("2026-12-12T10:00:00Z"), ZoneOffset.UTC);
    private static final LocalDateTime FIXED_NOW = LocalDateTime.now(FIXED_CLOCK);

    @Mock
    private EventRepository eventRepository;

    @Mock
    private BookingRepository bookingRepository;

    private EventServiceImpl eventService;

    @BeforeEach
    void setUp() {
        eventService = new EventServiceImpl(eventRepository, bookingRepository, FIXED_CLOCK);
    }

    private Event sampleEvent() {
        return new Event(
                "EVT-CLEAN-01",
                "Clean Code Live",
                "Pune",
                "Workshop",
                FIXED_NOW.plusDays(14),
                new BigDecimal("499.00"),
                50
        );
    }

    @Test
    void getEventsUsesSearchWhenProvided() {
        Event event = sampleEvent();
        when(eventRepository.searchUpcomingEvents(
                eq(FIXED_NOW), eq("Pune"), any(Pageable.class)
        )).thenReturn(new PageImpl<>(List.of(event)));

        PagedResponse<EventResponse> result = eventService.getEvents(" Pune ", 0, 10);

        assertThat(result.content()).hasSize(1);
        assertThat(result.content().getFirst().name()).isEqualTo("Clean Code Live");
        verify(eventRepository, never()).findByEventDateTimeAfter(any(LocalDateTime.class), any(Pageable.class));
    }

    @Test
    void getEventsListsUpcomingEventsWhenSearchBlank() {
        Event event = sampleEvent();
        when(eventRepository.findByEventDateTimeAfter(eq(FIXED_NOW), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(event)));

        PagedResponse<EventResponse> result = eventService.getEvents("   ", 0, 10);

        assertThat(result.content()).hasSize(1);
        verify(eventRepository, never()).searchUpcomingEvents(any(), any(), any());
    }

    @Test
    void createEventSetsAvailableSeatsEqualToTotalSeats() {
        EventRequest request = new EventRequest(
                "evt-spring-01",
                " Spring Summit ",
                " Bengaluru ",
                " Conference ",
                LocalDateTime.now().plusDays(20),
                new BigDecimal("999.00"),
                100
        );
        when(eventRepository.existsByEventCode("EVT-SPRING-01")).thenReturn(false);
        when(eventRepository.save(any(Event.class))).thenAnswer(inv -> inv.getArgument(0));

        EventResponse response = eventService.createEvent(request);

        assertThat(response.eventCode()).isEqualTo("EVT-SPRING-01");
        assertThat(response.name()).isEqualTo("Spring Summit");
        assertThat(response.totalSeats()).isEqualTo(100);
        assertThat(response.availableSeats()).isEqualTo(100);
    }

    @Test
    void createEventThrowsOnDuplicateEventCode() {
        EventRequest request = new EventRequest(
                "EVT-DUP",
                "Duplicate",
                "Pune",
                "Tech",
                LocalDateTime.now().plusDays(5),
                new BigDecimal("100.00"),
                20
        );
        when(eventRepository.existsByEventCode("EVT-DUP")).thenReturn(true);

        assertThatThrownBy(() -> eventService.createEvent(request))
                .isInstanceOf(DuplicateResourceException.class);
        verify(eventRepository, never()).save(any());
    }

    @Test
    void updateEventAdjustsAvailableSeatsAndRejectsBelowBooked() {
        Event event = sampleEvent();
        event.reserveSeats(20); // 20 booked, 30 available out of 50
        when(eventRepository.findById(1L)).thenReturn(Optional.of(event));
        when(eventRepository.save(any(Event.class))).thenAnswer(inv -> inv.getArgument(0));

        EventRequest validUpdate = new EventRequest(
                "EVT-CLEAN-01",
                "Clean Code Live v2",
                "Pune",
                "Workshop",
                LocalDateTime.now().plusDays(15),
                new BigDecimal("599.00"),
                60
        );
        EventResponse updated = eventService.updateEvent(1L, validUpdate);
        assertThat(updated.totalSeats()).isEqualTo(60);
        assertThat(updated.availableSeats()).isEqualTo(40);

        EventRequest invalidUpdate = new EventRequest(
                "EVT-CLEAN-01",
                "Clean Code Live v2",
                "Pune",
                "Workshop",
                LocalDateTime.now().plusDays(15),
                new BigDecimal("599.00"),
                15
        );
        assertThatThrownBy(() -> eventService.updateEvent(1L, invalidUpdate))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("already booked seats (20)");
    }

    @Test
    void deleteEventBlocksWhenConfirmedBookingsExist() {
        Event event = sampleEvent();
        when(eventRepository.findById(1L)).thenReturn(Optional.of(event));
        when(bookingRepository.existsByEventIdAndStatus(1L, BookingStatus.CONFIRMED)).thenReturn(true);

        assertThatThrownBy(() -> eventService.deleteEvent(1L))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("confirmed bookings");
        verify(eventRepository, never()).delete(any(Event.class));
    }

    @Test
    void deleteEventSucceedsWhenNoConfirmedBookings() {
        Event event = sampleEvent();
        when(eventRepository.findById(1L)).thenReturn(Optional.of(event));
        when(bookingRepository.existsByEventIdAndStatus(1L, BookingStatus.CONFIRMED)).thenReturn(false);

        eventService.deleteEvent(1L);

        verify(bookingRepository).deleteByEventId(1L);
        verify(eventRepository).delete(event);
    }

    @Test
    void searchEventsDelegatesToSpecificationAndValidatesRanges() {
        Event event = sampleEvent();
        when(eventRepository.findAll(ArgumentMatchers.<Specification<Event>>any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(event)));

        PagedResponse<EventResponse> result = eventService.searchEvents(
                "Clean", "Pune", "Workshop",
                LocalDateTime.now().plusDays(1), LocalDateTime.now().plusDays(30),
                new BigDecimal("100"), new BigDecimal("600"),
                0, 10
        );

        assertThat(result.content()).hasSize(1);
        verify(eventRepository).findAll(ArgumentMatchers.<Specification<Event>>any(), any(Pageable.class));

        assertThatThrownBy(() -> eventService.searchEvents(
                null, null, null,
                LocalDateTime.now().plusDays(10), LocalDateTime.now().plusDays(2),
                null, null, 0, 10
        )).isInstanceOf(BadRequestException.class);

        assertThatThrownBy(() -> eventService.searchEvents(
                null, null, null, null, null,
                new BigDecimal("500"), new BigDecimal("100"), 0, 10
        )).isInstanceOf(BadRequestException.class);
    }

    @Test
    void addSeatsIncreasesTotalAndAvailableSeats() {
        Event event = sampleEvent(); // 50 total, 50 available
        event.reserveSeats(10); // 40 available
        when(eventRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(event));
        when(eventRepository.save(any(Event.class))).thenAnswer(inv -> inv.getArgument(0));

        EventResponse response = eventService.addSeats(1L, 50);

        assertThat(response.totalSeats()).isEqualTo(100);
        assertThat(response.availableSeats()).isEqualTo(90);
    }

    @Test
    void addSeatsRejectsZeroOrNegativeAndThrowsWhenMissing() {
        assertThatThrownBy(() -> eventService.addSeats(1L, 0))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> eventService.addSeats(1L, -5))
                .isInstanceOf(BadRequestException.class);
        verify(eventRepository, never()).findByIdForUpdate(any());

        when(eventRepository.findByIdForUpdate(99L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> eventService.addSeats(99L, 10))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void getEventByIdThrowsWhenMissing() {
        when(eventRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> eventService.getEventById(99L))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
