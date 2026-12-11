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
import java.time.LocalDateTime;
import java.util.List;

@Service
public class BookingServiceImpl implements BookingService {

    private final BookingRepository bookingRepository;
    private final EventRepository eventRepository;
    private final UserRepository userRepository;

    public BookingServiceImpl(
            BookingRepository bookingRepository,
            EventRepository eventRepository,
            UserRepository userRepository
    ) {
        this.bookingRepository = bookingRepository;
        this.eventRepository = eventRepository;
        this.userRepository = userRepository;
    }

    @Override
    @Transactional
    public BookingResponse createBooking(String userEmail, BookingRequest request) {
        User user = findUserByEmail(userEmail);
        Event event = eventRepository.findByIdForUpdate(request.eventId())
                .orElseThrow(() -> new ResourceNotFoundException("Event not found with id: " + request.eventId()));

        if (event.getEventDate().isBefore(LocalDateTime.now())) {
            throw new BadRequestException("Cannot book tickets for a past event");
        }
        if (event.getAvailableSeats() < request.seatsBooked()) {
            throw new InsufficientSeatsException(
                    "Only " + event.getAvailableSeats() + " seat(s) remaining for this event"
            );
        }

        event.reserveSeats(request.seatsBooked());
        BigDecimal totalAmount = event.getPrice().multiply(BigDecimal.valueOf(request.seatsBooked()));

        Booking booking = new Booking(user, event, request.seatsBooked(), totalAmount);
        Booking saved = bookingRepository.save(booking);
        return BookingResponse.from(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<BookingResponse> getMyBookings(String userEmail) {
        User user = findUserByEmail(userEmail);
        return bookingRepository.findByUserIdOrderByCreatedAtDesc(user.getId())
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
        verifyOwnerOrAdmin(booking, requester);

        if (booking.getStatus() == BookingStatus.CANCELLED) {
            throw new IllegalStateException("Booking is already cancelled");
        }

        Event event = eventRepository.findByIdForUpdate(booking.getEvent().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Event not found"));
        if (event.getEventDate().isBefore(LocalDateTime.now())) {
            throw new BadRequestException("Cannot cancel booking for a past event");
        }

        booking.cancel();
        event.releaseSeats(booking.getSeatsBooked());
        return BookingResponse.from(bookingRepository.save(booking));
    }

    @Override
    @Transactional(readOnly = true)
    public List<BookingResponse> getAllBookings(Long eventId) {
        List<Booking> bookings = (eventId != null)
                ? bookingRepository.findByEventIdOrderByCreatedAtDesc(eventId)
                : bookingRepository.findAllByOrderByCreatedAtDesc();
        return bookings.stream().map(BookingResponse::from).toList();
    }

    private User findUserByEmail(String email) {
        String normalizedEmail = email == null ? "" : email.trim().toLowerCase();
        return userRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private Booking findBookingWithDetails(Long bookingId) {
        return bookingRepository.findWithDetailsById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found with id: " + bookingId));
    }

    private void verifyOwnerOrAdmin(Booking booking, User requester) {
        boolean isOwner = booking.getUser().getEmail().equals(requester.getEmail());
        boolean isAdmin = requester.getRole() == Role.ADMIN;
        if (!isOwner && !isAdmin) {
            throw new UnauthorizedActionException("You are not authorized to access this booking");
        }
    }
}
