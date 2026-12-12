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
import com.incubyte.ticketbooking.exception.ResourceNotFoundException;
import com.incubyte.ticketbooking.exception.UnauthorizedActionException;
import com.incubyte.ticketbooking.repository.BookingRepository;
import com.incubyte.ticketbooking.repository.EventRepository;
import com.incubyte.ticketbooking.repository.UserRepository;
import com.incubyte.ticketbooking.service.BookingService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class BookingServiceImpl implements BookingService {

    private final BookingRepository bookingRepository;
    private final EventRepository eventRepository;
    private final UserRepository userRepository;
    private final Clock clock;

    public BookingServiceImpl(
            BookingRepository bookingRepository,
            EventRepository eventRepository,
            UserRepository userRepository,
            Clock clock
    ) {
        this.bookingRepository = bookingRepository;
        this.eventRepository = eventRepository;
        this.userRepository = userRepository;
        this.clock = clock;
    }

    @Override
    @Transactional
    public BookingResponse createBooking(String userEmail, BookingRequest request) {
        if (request == null || request.numberOfTickets() == null || request.numberOfTickets() < 1) {
            throw new BadRequestException("Number of tickets must be at least 1");
        }

        User user = findUserByEmail(userEmail);
        Event event = findEventForUpdate(request.eventId());
        ensureEventIsUpcoming(event, "Cannot book tickets for a past event");

        if (event.getAvailableSeats() < request.numberOfTickets()) {
            throw new InsufficientSeatsException(
                    "Only " + event.getAvailableSeats() + " seat(s) remaining for this event"
            );
        }

        event.reserveSeats(request.numberOfTickets());
        BigDecimal totalPrice = event.getTicketPrice().multiply(BigDecimal.valueOf(request.numberOfTickets()));

        Booking booking = new Booking(
                user,
                event,
                request.numberOfTickets(),
                totalPrice,
                LocalDateTime.now(clock)
        );
        return BookingResponse.from(bookingRepository.save(booking));
    }

    @Override
    @Transactional(readOnly = true)
    public List<BookingResponse> getMyBookings(String userEmail) {
        User user = findUserByEmail(userEmail);
        return bookingRepository.findByUserIdOrderByBookingDateTimeDesc(user.getId())
                .stream()
                .map(BookingResponse::from)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public BookingResponse getBookingById(Long bookingId, String requesterEmail) {
        Booking booking = findBookingWithDetails(bookingId);
        User requester = findUserByEmail(requesterEmail);
        verifyOwnerOrAdmin(booking, requester);
        return BookingResponse.from(booking);
    }

    @Override
    @Transactional
    public BookingResponse cancelBooking(Long bookingId, String requesterEmail) {
        Booking booking = findBookingWithDetails(bookingId);
        User requester = findUserByEmail(requesterEmail);
        verifyOwner(booking, requester);

        if (booking.getStatus() == BookingStatus.CANCELLED) {
            throw new IllegalStateException("Booking is already cancelled");
        }

        Event event = findEventForUpdate(booking.getEvent().getId());
        ensureEventIsUpcoming(event, "Cannot cancel booking for a past event");

        booking.cancel();
        event.releaseSeats(booking.getNumberOfTickets());
        return BookingResponse.from(bookingRepository.save(booking));
    }

    @Override
    @Transactional(readOnly = true)
    public List<BookingResponse> getAllBookings(Long eventId) {
        List<Booking> bookings = (eventId != null)
                ? bookingRepository.findByEventIdOrderByBookingDateTimeDesc(eventId)
                : bookingRepository.findAllByOrderByBookingDateTimeDesc();
        return bookings.stream().map(BookingResponse::from).toList();
    }

    private User findUserByEmail(String email) {
        String normalizedEmail = email == null ? "" : email.trim().toLowerCase();
        return userRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private Event findEventForUpdate(Long eventId) {
        return eventRepository.findByIdForUpdate(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("Event not found with id: " + eventId));
    }

    private void ensureEventIsUpcoming(Event event, String message) {
        if (!event.getEventDateTime().isAfter(LocalDateTime.now(clock))) {
            throw new BadRequestException(message);
        }
    }

    private Booking findBookingWithDetails(Long bookingId) {
        return bookingRepository.findWithDetailsById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found with id: " + bookingId));
    }

    private void verifyOwner(Booking booking, User requester) {
        if (!isOwner(booking, requester)) {
            throw new UnauthorizedActionException("Only the user who created this booking can cancel it");
        }
    }

    private void verifyOwnerOrAdmin(Booking booking, User requester) {
        boolean isAdmin = requester.getRole() == Role.ADMIN;
        if (!isOwner(booking, requester) && !isAdmin) {
            throw new UnauthorizedActionException("You are not authorized to access this booking");
        }
    }

    private boolean isOwner(Booking booking, User requester) {
        return booking.getUser().getEmail().equalsIgnoreCase(requester.getEmail());
    }
}
