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
        return new Event("Tech Talk", "Desc", "Pune", LocalDateTime.now().plusDays(5), seats, new BigDecimal(price));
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
        assertThat(response.seatsBooked()).isEqualTo(3);
        assertThat(response.totalAmount()).isEqualByComparingTo("750.00");
        assertThat(response.status()).isEqualTo(BookingStatus.CONFIRMED);
    }

    @Test
    void createBookingThrowsWhenInsufficientSeats() {
        User alice = user("alice@example.com", Role.USER);
        Event event = futureEvent(2, "250.00");

        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(alice));
        when(eventRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(event));

        assertThatThrownBy(() -> bookingService.createBooking("alice@example.com", new BookingRequest(1L, 5)))
                .isInstanceOf(InsufficientSeatsException.class);
        verify(bookingRepository, never()).save(any());
    }

    @Test
    void createBookingRejectsPastEvent() {
        User alice = user("alice@example.com", Role.USER);
        Event pastEvent = new Event("Past", "Desc", "Pune", LocalDateTime.now().minusDays(1), 10, new BigDecimal("100.00"));

        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(alice));
        when(eventRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(pastEvent));

        assertThatThrownBy(() -> bookingService.createBooking("alice@example.com", new BookingRequest(1L, 1)))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("past event");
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
}
