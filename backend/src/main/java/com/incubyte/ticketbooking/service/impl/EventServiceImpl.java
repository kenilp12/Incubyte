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
import com.incubyte.ticketbooking.service.EventService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EventServiceImpl implements EventService {

    private final EventRepository eventRepository;
    private final BookingRepository bookingRepository;

    public EventServiceImpl(EventRepository eventRepository, BookingRepository bookingRepository) {
        this.eventRepository = eventRepository;
        this.bookingRepository = bookingRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public PagedResponse<EventResponse> getEvents(String search, int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 50);
        Pageable pageable = PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.ASC, "eventDate"));

        Page<Event> events;
        if (search != null && !search.isBlank()) {
            String term = search.trim();
            events = eventRepository.findByTitleContainingIgnoreCaseOrVenueContainingIgnoreCase(term, term, pageable);
        } else {
            events = eventRepository.findAll(pageable);
        }
        return PagedResponse.from(events.map(EventResponse::from));
    }

    @Override
    @Transactional(readOnly = true)
    public EventResponse getEventById(Long id) {
        Event event = findEventOrThrow(id);
        return EventResponse.from(event);
    }

    @Override
    @Transactional
    public EventResponse createEvent(EventRequest request) {
        Event event = new Event(
                request.title().trim(),
                request.description() == null ? "" : request.description().trim(),
                request.venue().trim(),
                request.eventDate(),
                request.totalSeats(),
                request.price()
        );
        return EventResponse.from(eventRepository.save(event));
    }

    @Override
    @Transactional
    public EventResponse updateEvent(Long id, EventRequest request) {
        Event event = findEventOrThrow(id);
        int bookedSeats = event.getTotalSeats() - event.getAvailableSeats();
        if (request.totalSeats() < bookedSeats) {
            throw new BadRequestException(
                    "Total seats cannot be less than already booked seats (" + bookedSeats + ")"
            );
        }

        event.setTitle(request.title().trim());
        event.setDescription(request.description() == null ? "" : request.description().trim());
        event.setVenue(request.venue().trim());
        event.setEventDate(request.eventDate());
        event.setTotalSeats(request.totalSeats());
        event.setAvailableSeats(request.totalSeats() - bookedSeats);
        event.setPrice(request.price());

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

    private Event findEventOrThrow(Long id) {
        return eventRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Event not found with id: " + id));
    }
}
