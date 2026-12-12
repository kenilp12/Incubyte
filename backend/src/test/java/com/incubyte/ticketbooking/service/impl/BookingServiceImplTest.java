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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BookingServiceImplTest {

    @Mock
    private BookingRepository bookingRepository;

    @Mock
    private EventRepository eventRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private BookingServiceImpl bookingService;

    private User user(String email, Role role) {
        return new User("Test User", email, "hash", role);
    }

    private Event futureEvent(int seats, String price) {
        return new Event(
                "EVT-TECH-01",
                "Tech Talk",
                "Pune",
                "Tech",
                LocalDateTime.now().plusDays(5),
                new BigDecimal(price),
                seats
        );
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
        Event pastEvent = new Event(
                "EVT-PAST",
                "Past",
                "Pune",
                "Tech",
                LocalDateTime.now().minusDays(1),
                new BigDecimal("100.00"),
                10
        );

        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(alice));
        when(eventRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(pastEvent));

        assertThatThrownBy(() -> bookingService.createBooking("alice@example.com", new BookingRequest(1L, 1)))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("past event");
        assertThat(pastEvent.getAvailableSeats()).isEqualTo(10);
        verify(bookingRepository, never()).save(any());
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
    void cancelBookingAllowsAdminForAnyUsersBooking() {
        User alice = user("alice@example.com", Role.USER);
        User admin = user("admin@example.com", Role.ADMIN);
        Event event = futureEvent(10, "150.00");
        event.reserveSeats(2);
        Booking booking = new Booking(alice, event, 2, new BigDecimal("300.00"));

        when(bookingRepository.findWithDetailsById(10L)).thenReturn(Optional.of(booking));
        when(userRepository.findByEmail("admin@example.com")).thenReturn(Optional.of(admin));
        when(eventRepository.findByIdForUpdate(any())).thenReturn(Optional.of(event));
        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));

        BookingResponse response = bookingService.cancelBooking(10L, "admin@example.com");

        assertThat(response.status()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(event.getAvailableSeats()).isEqualTo(10);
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
        Event pastEvent = new Event(
                "EVT-PAST-02",
                "Past Event",
                "Pune",
                "Tech",
                LocalDateTime.now().minusDays(1),
                new BigDecimal("150.00"),
                10
        );
        pastEvent.reserveSeats(3);
        Booking booking = new Booking(alice, pastEvent, 3, new BigDecimal("450.00"));

        when(bookingRepository.findWithDetailsById(10L)).thenReturn(Optional.of(booking));
        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(alice));
        when(eventRepository.findByIdForUpdate(any())).thenReturn(Optional.of(pastEvent));

        assertThatThrownBy(() -> bookingService.cancelBooking(10L, "alice@example.com"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("past event");
        assertThat(pastEvent.getAvailableSeats()).isEqualTo(7);
        assertThat(booking.getStatus()).isEqualTo(BookingStatus.CONFIRMED);
    }
}
