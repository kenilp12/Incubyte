package com.incubyte.ticketbooking.service.impl;

import com.incubyte.ticketbooking.dto.request.EventRequest;
import com.incubyte.ticketbooking.dto.response.EventResponse;
import com.incubyte.ticketbooking.dto.response.PagedResponse;
import com.incubyte.ticketbooking.entity.BookingStatus;
import com.incubyte.ticketbooking.entity.Event;
import com.incubyte.ticketbooking.exception.BadRequestException;
import com.incubyte.ticketbooking.exception.ResourceNotFoundException;
import com.incubyte.ticketbooking.repository.BookingRepository;
import com.incubyte.ticketbooking.repository.EventRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EventServiceImplTest {

    @Mock
    private EventRepository eventRepository;

    @Mock
    private BookingRepository bookingRepository;

    @InjectMocks
    private EventServiceImpl eventService;

    private Event sampleEvent() {
        return new Event(
                "Clean Code Live",
                "Workshop",
                "Pune",
                LocalDateTime.now().plusDays(14),
                50,
                new BigDecimal("499.00")
        );
    }

    @Test
    void getEventsUsesSearchWhenProvided() {
        Event event = sampleEvent();
        when(eventRepository.findByTitleContainingIgnoreCaseOrVenueContainingIgnoreCase(
                eq("Pune"), eq("Pune"), any(Pageable.class)
        )).thenReturn(new PageImpl<>(List.of(event)));

        PagedResponse<EventResponse> result = eventService.getEvents(" Pune ", 0, 10);

        assertThat(result.content()).hasSize(1);
        assertThat(result.content().getFirst().title()).isEqualTo("Clean Code Live");
        verify(eventRepository, never()).findAll(any(Pageable.class));
    }

    @Test
    void createEventSetsAvailableSeatsEqualToTotalSeats() {
        EventRequest request = new EventRequest(
                " Spring Summit ",
                " Tech conf ",
                " Bengaluru ",
                LocalDateTime.now().plusDays(20),
                100,
                new BigDecimal("999.00")
        );
        when(eventRepository.save(any(Event.class))).thenAnswer(inv -> inv.getArgument(0));

        EventResponse response = eventService.createEvent(request);

        assertThat(response.title()).isEqualTo("Spring Summit");
        assertThat(response.totalSeats()).isEqualTo(100);
        assertThat(response.availableSeats()).isEqualTo(100);
    }

    @Test
    void updateEventAdjustsAvailableSeatsAndRejectsBelowBooked() {
        Event event = sampleEvent();
        event.reserveSeats(20); // 20 booked, 30 available out of 50
        when(eventRepository.findById(1L)).thenReturn(Optional.of(event));
        when(eventRepository.save(any(Event.class))).thenAnswer(inv -> inv.getArgument(0));

        EventRequest validUpdate = new EventRequest(
                "Clean Code Live v2",
                "Updated",
                "Pune",
                LocalDateTime.now().plusDays(15),
                60,
                new BigDecimal("599.00")
        );
        EventResponse updated = eventService.updateEvent(1L, validUpdate);
        assertThat(updated.totalSeats()).isEqualTo(60);
        assertThat(updated.availableSeats()).isEqualTo(40);

        EventRequest invalidUpdate = new EventRequest(
                "Clean Code Live v2",
                "Updated",
                "Pune",
                LocalDateTime.now().plusDays(15),
                15,
                new BigDecimal("599.00")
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
        verify(eventRepository, never()).delete(any());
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
    void getEventByIdThrowsWhenMissing() {
        when(eventRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> eventService.getEventById(99L))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
