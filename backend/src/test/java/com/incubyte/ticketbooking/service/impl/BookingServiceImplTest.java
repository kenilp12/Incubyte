package com.incubyte.ticketbooking.service.impl;

import com.incubyte.ticketbooking.dto.request.BookingRequest;
import com.incubyte.ticketbooking.dto.response.BookingResponse;
import com.incubyte.ticketbooking.entity.Booking;
import com.incubyte.ticketbooking.entity.BookingStatus;
import com.incubyte.ticketbooking.entity.Event;
import com.incubyte.ticketbooking.entity.Role;
import com.incubyte.ticketbooking.entity.User;
import com.incubyte.ticketbooking.exception.BadRequestException;
import com.incubyte.ticketbooking.exception.InsufficientSeatsException;
import com.incubyte.ticketbooking.exception.UnauthorizedActionException;
import com.incubyte.ticketbooking.repository.BookingRepository;
import com.incubyte.ticketbooking.repository.EventRepository;
import com.incubyte.ticketbooking.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BookingServiceImplTest {

    private static final Clock FIXED_CLOCK = Clock.fixed(Instant.parse("2026-12-12T10:00:00Z"), ZoneOffset.UTC);
    private static final LocalDateTime FIXED_NOW = LocalDateTime.now(FIXED_CLOCK);

    @Mock
    private BookingRepository bookingRepository;

    @Mock
    private EventRepository eventRepository;

    @Mock
    private UserRepository userRepository;

    private BookingServiceImpl bookingService;

    @BeforeEach
    void setUp() {
        bookingService = new BookingServiceImpl(bookingRepository, eventRepository, userRepository, FIXED_CLOCK);
    }

    private User user(String email, Role role) {
        return new User("Test User", email, "hash", role);
    }

    private Event eventAt(LocalDateTime dateTime, int seats, String price) {
        return new Event(
                "EVT-TECH-01",
                "Tech Talk",
                "Pune",
                "Tech",
                dateTime,
                new BigDecimal(price),
                seats
        );
    }

    private Event futureEvent(int seats, String price) {
        return eventAt(FIXED_NOW.plusDays(5), seats, price);
    }

    @Test
    void createBookingReservesSeatsAndCalculatesTotalServerSide() {
        User alice = user("alice@example.com", Role.USER);
        Event event = futureEvent(10, "250.00");

        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(alice));
        when(eventRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(event));
        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));

        BookingResponse response = bookingService.createBooking("alice@example.com", new BookingRequest(1L, 3));

        assertThat(event.getAvailableSeats()).isEqualTo(7);
        assertThat(response.numberOfTickets()).isEqualTo(3);
        assertThat(response.totalPrice()).isEqualByComparingTo("750.00");
        assertThat(response.status()).isEqualTo(BookingStatus.CONFIRMED);
    }

    @Test
    void createBookingThrowsWhenInsufficientSeatsAndLeavesAvailableSeatsUnchanged() {
        User alice = user("alice@example.com", Role.USER);
        Event event = futureEvent(2, "250.00");

        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(alice));
        when(eventRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(event));

        assertThatThrownBy(() -> bookingService.createBooking("alice@example.com", new BookingRequest(1L, 5)))
                .isInstanceOf(InsufficientSeatsException.class);
        assertThat(event.getAvailableSeats()).isEqualTo(2);
        verify(bookingRepository, never()).save(any());
    }

    @Test
    void createBookingRejectsZeroTickets() {
        assertThatThrownBy(() -> bookingService.createBooking("alice@example.com", new BookingRequest(1L, 0)))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("at least 1");
        verifyNoInteractions(eventRepository, bookingRepository);
    }

    @Test
    void createBookingRejectsNegativeTickets() {
        assertThatThrownBy(() -> bookingService.createBooking("alice@example.com", new BookingRequest(1L, -3)))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("at least 1");
        verifyNoInteractions(eventRepository, bookingRepository);
    }

    @Test
    void createBookingRejectsNullTickets() {
        assertThatThrownBy(() -> bookingService.createBooking("alice@example.com", new BookingRequest(1L, null)))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("at least 1");
        verifyNoInteractions(eventRepository, bookingRepository);
    }

    @Test
    void createBookingThrowsWhenSoldOutAndLeavesAvailableSeatsZero() {
        User alice = user("alice@example.com", Role.USER);
        Event event = futureEvent(5, "250.00");
        event.reserveSeats(5); // 0 remaining

        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(alice));
        when(eventRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(event));

        assertThatThrownBy(() -> bookingService.createBooking("alice@example.com", new BookingRequest(1L, 1)))
                .isInstanceOf(InsufficientSeatsException.class)
                .hasMessageContaining("0 seat(s) remaining");
        assertThat(event.getAvailableSeats()).isZero();
        verify(bookingRepository, never()).save(any());
    }

    @Test
    void createBookingCalculatesTotalPriceAccuratelyAndDecreasesAvailableSeats() {
        User alice = user("alice@example.com", Role.USER);
        Event event = futureEvent(12, "199.50");

        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(alice));
        when(eventRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(event));
        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));

        BookingResponse response = bookingService.createBooking("alice@example.com", new BookingRequest(1L, 4));

        assertThat(response.totalPrice()).isEqualByComparingTo("798.00");
        assertThat(event.getAvailableSeats()).isEqualTo(8);
    }

    @Test
    void createBookingRejectsPastEventWithoutModifyingSeats() {
        User alice = user("alice@example.com", Role.USER);
        Event pastEvent = eventAt(FIXED_NOW.minusDays(1), 10, "100.00");

        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(alice));
        when(eventRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(pastEvent));

        assertThatThrownBy(() -> bookingService.createBooking("alice@example.com", new BookingRequest(1L, 1)))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("past event");
        assertThat(pastEvent.getAvailableSeats()).isEqualTo(10);
        verify(bookingRepository, never()).save(any());
    }

    @Test
    void createBookingRejectsAlreadyStartedEventWithoutModifyingSeats() {
        User alice = user("alice@example.com", Role.USER);
        Event startedEvent = eventAt(FIXED_NOW.minusSeconds(1), 10, "100.00");

        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(alice));
        when(eventRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(startedEvent));

        assertThatThrownBy(() -> bookingService.createBooking("alice@example.com", new BookingRequest(1L, 2)))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("past event");
        assertThat(startedEvent.getAvailableSeats()).isEqualTo(10);
        verify(bookingRepository, never()).save(any());
    }

    @Test
    void createBookingRejectsEventAtExactStartTimeWithoutModifyingSeats() {
        User alice = user("alice@example.com", Role.USER);
        Event startingNowEvent = eventAt(FIXED_NOW, 10, "100.00");

        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(alice));
        when(eventRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(startingNowEvent));

        assertThatThrownBy(() -> bookingService.createBooking("alice@example.com", new BookingRequest(1L, 1)))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("past event");
        assertThat(startingNowEvent.getAvailableSeats()).isEqualTo(10);
        verify(bookingRepository, never()).save(any());
    }

    @Test
    void createBookingSucceedsForFutureEventOneSecondBeforeStart() {
        User alice = user("alice@example.com", Role.USER);
        Event soonEvent = eventAt(FIXED_NOW.plusSeconds(1), 10, "100.00");

        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(alice));
        when(eventRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(soonEvent));
        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));

        BookingResponse response = bookingService.createBooking("alice@example.com", new BookingRequest(1L, 1));

        assertThat(response.status()).isEqualTo(BookingStatus.CONFIRMED);
        assertThat(response.bookingDateTime()).isEqualTo(FIXED_NOW);
        assertThat(soonEvent.getAvailableSeats()).isEqualTo(9);
    }

    @Test
    void cancelBookingRestoresSeatsForOwner() {
        User alice = user("alice@example.com", Role.USER);
        Event event = futureEvent(10, "150.00");
        event.reserveSeats(4);
        Booking booking = new Booking(alice, event, 4, new BigDecimal("600.00"));

        when(bookingRepository.findWithDetailsById(10L)).thenReturn(Optional.of(booking));
        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(alice));
        when(eventRepository.findByIdForUpdate(any())).thenReturn(Optional.of(event));
        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));

        BookingResponse response = bookingService.cancelBooking(10L, "alice@example.com");

        assertThat(response.status()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(event.getAvailableSeats()).isEqualTo(10);
    }

    @Test
    void cancelBookingRejectsAnotherUserEvenIfAdmin() {
        User alice = user("alice@example.com", Role.USER);
        User admin = user("admin@example.com", Role.ADMIN);
        Event event = futureEvent(10, "150.00");
        event.reserveSeats(2);
        Booking booking = new Booking(alice, event, 2, new BigDecimal("300.00"), FIXED_NOW);

        when(bookingRepository.findWithDetailsById(10L)).thenReturn(Optional.of(booking));
        when(userRepository.findByEmail("admin@example.com")).thenReturn(Optional.of(admin));

        assertThatThrownBy(() -> bookingService.cancelBooking(10L, "admin@example.com"))
                .isInstanceOf(UnauthorizedActionException.class)
                .hasMessageContaining("Only the user who created this booking can cancel it");
        assertThat(booking.getStatus()).isEqualTo(BookingStatus.CONFIRMED);
        assertThat(event.getAvailableSeats()).isEqualTo(8);
        verify(bookingRepository, never()).save(any());
    }

    @Test
    void cancelBookingRejectsDifferentNonAdminUser() {
        User alice = user("alice@example.com", Role.USER);
        User bob = user("bob@example.com", Role.USER);
        Event event = futureEvent(10, "150.00");
        Booking booking = new Booking(alice, event, 2, new BigDecimal("300.00"));

        when(bookingRepository.findWithDetailsById(10L)).thenReturn(Optional.of(booking));
        when(userRepository.findByEmail("bob@example.com")).thenReturn(Optional.of(bob));

        assertThatThrownBy(() -> bookingService.cancelBooking(10L, "bob@example.com"))
                .isInstanceOf(UnauthorizedActionException.class);
        verify(bookingRepository, never()).save(any());
    }

    @Test
    void cancelBookingThrowsWhenAlreadyCancelled() {
        User alice = user("alice@example.com", Role.USER);
        Event event = futureEvent(10, "150.00");
        Booking booking = new Booking(alice, event, 2, new BigDecimal("300.00"));
        booking.cancel();

        when(bookingRepository.findWithDetailsById(10L)).thenReturn(Optional.of(booking));
        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(alice));

        assertThatThrownBy(() -> bookingService.cancelBooking(10L, "alice@example.com"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("already cancelled");
    }

    @Test
    void cancelBookingRejectsPastEventWithoutRestoringSeats() {
        User alice = user("alice@example.com", Role.USER);
        Event pastEvent = eventAt(FIXED_NOW.minusDays(1), 10, "150.00");
        pastEvent.reserveSeats(3);
        Booking booking = new Booking(alice, pastEvent, 3, new BigDecimal("450.00"), FIXED_NOW.minusDays(2));

        when(bookingRepository.findWithDetailsById(10L)).thenReturn(Optional.of(booking));
        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(alice));
        when(eventRepository.findByIdForUpdate(any())).thenReturn(Optional.of(pastEvent));

        assertThatThrownBy(() -> bookingService.cancelBooking(10L, "alice@example.com"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("past event");
        assertThat(pastEvent.getAvailableSeats()).isEqualTo(7);
        assertThat(booking.getStatus()).isEqualTo(BookingStatus.CONFIRMED);
        verify(bookingRepository, never()).save(any());
    }

    @Test
    void cancelBookingRejectsEventAtExactStartTimeWithoutRestoringSeats() {
        User alice = user("alice@example.com", Role.USER);
        Event exactStartEvent = eventAt(FIXED_NOW, 10, "150.00");
        exactStartEvent.reserveSeats(3);
        Booking booking = new Booking(alice, exactStartEvent, 3, new BigDecimal("450.00"), FIXED_NOW.minusDays(1));

        when(bookingRepository.findWithDetailsById(10L)).thenReturn(Optional.of(booking));
        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(alice));
        when(eventRepository.findByIdForUpdate(any())).thenReturn(Optional.of(exactStartEvent));

        assertThatThrownBy(() -> bookingService.cancelBooking(10L, "alice@example.com"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("past event");
        assertThat(exactStartEvent.getAvailableSeats()).isEqualTo(7);
        assertThat(booking.getStatus()).isEqualTo(BookingStatus.CONFIRMED);
        verify(bookingRepository, never()).save(any());
    }
}
