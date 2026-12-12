package com.incubyte.ticketbooking.controller;

import com.incubyte.ticketbooking.dto.request.AddSeatsRequest;
import com.incubyte.ticketbooking.dto.request.BookEventRequest;
import com.incubyte.ticketbooking.dto.request.BookingRequest;
import com.incubyte.ticketbooking.dto.request.EventRequest;
import com.incubyte.ticketbooking.dto.response.BookingResponse;
import com.incubyte.ticketbooking.dto.response.EventResponse;
import com.incubyte.ticketbooking.dto.response.PagedResponse;
import com.incubyte.ticketbooking.service.BookingService;
import com.incubyte.ticketbooking.service.EventService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@RestController
@RequestMapping("/api/events")
public class EventController {

    private final EventService eventService;
    private final BookingService bookingService;

    public EventController(EventService eventService, BookingService bookingService) {
        this.eventService = eventService;
        this.bookingService = bookingService;
    }

    @GetMapping
    public ResponseEntity<PagedResponse<EventResponse>> getEvents(
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        return ResponseEntity.ok(eventService.getEvents(search, page, size));
    }

    @GetMapping("/search")
    public ResponseEntity<PagedResponse<EventResponse>> searchEvents(
            @RequestParam(required = false) String name,
            @RequestParam(required = false) String venue,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        return ResponseEntity.ok(
                eventService.searchEvents(name, venue, category, startDate, endDate, minPrice, maxPrice, page, size)
        );
    }

    @GetMapping("/{id}")
    public ResponseEntity<EventResponse> getEventById(@PathVariable Long id) {
        return ResponseEntity.ok(eventService.getEventById(id));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<EventResponse> createEvent(@Valid @RequestBody EventRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(eventService.createEvent(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<EventResponse> updateEvent(
            @PathVariable Long id,
            @Valid @RequestBody EventRequest request
    ) {
        return ResponseEntity.ok(eventService.updateEvent(id, request));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> deleteEvent(@PathVariable Long id) {
        eventService.deleteEvent(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/add-seats")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<EventResponse> addSeats(
            @PathVariable Long id,
            @Valid @RequestBody AddSeatsRequest request
    ) {
        return ResponseEntity.ok(eventService.addSeats(id, request.seats()));
    }

    @PostMapping("/{id}/book")
    public ResponseEntity<BookingResponse> bookEvent(
            @PathVariable Long id,
            Authentication authentication,
            @Valid @RequestBody BookEventRequest request
    ) {
        BookingResponse response = bookingService.createBooking(
                authentication.getName(),
                new BookingRequest(id, request.tickets())
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
}
