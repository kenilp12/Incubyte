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
import com.incubyte.ticketbooking.repository.EventSpecifications;
import com.incubyte.ticketbooking.service.EventService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;

@Service
public class EventServiceImpl implements EventService {

    private final EventRepository eventRepository;
    private final BookingRepository bookingRepository;
    private final Clock clock;

    public EventServiceImpl(
            EventRepository eventRepository,
            BookingRepository bookingRepository,
            Clock clock
    ) {
        this.eventRepository = eventRepository;
        this.bookingRepository = bookingRepository;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public PagedResponse<EventResponse> getEvents(String search, int page, int size) {
        Pageable pageable = buildPageable(page, size);
        LocalDateTime now = LocalDateTime.now(clock);

        Page<Event> events = (search != null && !search.isBlank())
                ? eventRepository.searchUpcomingEvents(now, search.trim(), pageable)
                : eventRepository.findByEventDateTimeAfter(now, pageable);

        return PagedResponse.from(events.map(EventResponse::from));
    }

    @Override
    @Transactional(readOnly = true)
    public PagedResponse<EventResponse> searchEvents(
            String name,
            String venue,
            String category,
            LocalDateTime startDate,
            LocalDateTime endDate,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            int page,
            int size
    ) {
        validateSearchRanges(startDate, endDate, minPrice, maxPrice);
        Pageable pageable = buildPageable(page, size);

        Specification<Event> spec = EventSpecifications.filterUpcomingEvents(
                LocalDateTime.now(clock), name, venue, category, startDate, endDate, minPrice, maxPrice
        );
        Page<Event> events = eventRepository.findAll(spec, pageable);
        return PagedResponse.from(events.map(EventResponse::from));
    }

    @Override
    @Transactional(readOnly = true)
    public EventResponse getEventById(Long id) {
        return EventResponse.from(findEventOrThrow(id));
    }

    @Override
    @Transactional
    public EventResponse createEvent(EventRequest request) {
        String code = normalizeCode(request.eventCode());
        if (eventRepository.existsByEventCode(code)) {
            throw new DuplicateResourceException("An event with code '" + code + "' already exists");
        }

        Event event = new Event(
                code,
                request.name().trim(),
                request.venue().trim(),
                request.category().trim(),
                request.eventDateTime(),
                request.ticketPrice(),
                request.totalSeats()
        );
        return EventResponse.from(eventRepository.save(event));
    }

    @Override
    @Transactional
    public EventResponse updateEvent(Long id, EventRequest request) {
        Event event = findEventOrThrow(id);
        String code = normalizeCode(request.eventCode());
        if (!event.getEventCode().equalsIgnoreCase(code) && eventRepository.existsByEventCode(code)) {
            throw new DuplicateResourceException("An event with code '" + code + "' already exists");
        }

        int bookedSeats = event.getTotalSeats() - event.getAvailableSeats();
        if (request.totalSeats() < bookedSeats) {
            throw new BadRequestException(
                    "Total seats cannot be less than already booked seats (" + bookedSeats + ")"
            );
        }

        applyUpdates(event, request, code, bookedSeats);
        return EventResponse.from(eventRepository.save(event));
    }

    @Override
    @Transactional
    public EventResponse addSeats(Long id, int seats) {
        if (seats < 1) {
            throw new BadRequestException("Seats to add must be at least 1");
        }
        Event event = eventRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Event not found with id: " + id));
        event.addSeats(seats);
        return EventResponse.from(eventRepository.save(event));
    }

    @Override
    @Transactional
    public void deleteEvent(Long id) {
        Event event = findEventOrThrow(id);
        if (bookingRepository.existsByEventIdAndStatus(id, BookingStatus.CONFIRMED)) {
            throw new IllegalStateException("Cannot delete an event with confirmed bookings");
        }
        bookingRepository.deleteByEventId(id);
        eventRepository.delete(event);
    }

    private Pageable buildPageable(int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 50);
        return PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.ASC, "eventDateTime"));
    }

    private void validateSearchRanges(
            LocalDateTime startDate,
            LocalDateTime endDate,
            BigDecimal minPrice,
            BigDecimal maxPrice
    ) {
        if (startDate != null && endDate != null && startDate.isAfter(endDate)) {
            throw new BadRequestException("startDate must be before or equal to endDate");
        }
        if (minPrice != null && minPrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new BadRequestException("minPrice cannot be negative");
        }
        if (maxPrice != null && maxPrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new BadRequestException("maxPrice cannot be negative");
        }
        if (minPrice != null && maxPrice != null && minPrice.compareTo(maxPrice) > 0) {
            throw new BadRequestException("minPrice cannot be greater than maxPrice");
        }
    }

    private Event findEventOrThrow(Long id) {
        return eventRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Event not found with id: " + id));
    }

    private String normalizeCode(String eventCode) {
        return eventCode.trim().toUpperCase();
    }

    private void applyUpdates(Event event, EventRequest request, String code, int bookedSeats) {
        event.setEventCode(code);
        event.setName(request.name().trim());
        event.setVenue(request.venue().trim());
        event.setCategory(request.category().trim());
        event.setEventDateTime(request.eventDateTime());
        event.setTicketPrice(request.ticketPrice());
        event.setTotalSeats(request.totalSeats());
        event.setAvailableSeats(request.totalSeats() - bookedSeats);
    }
}
