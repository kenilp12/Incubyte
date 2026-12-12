package com.incubyte.ticketbooking.service;

import com.incubyte.ticketbooking.dto.request.EventRequest;
import com.incubyte.ticketbooking.dto.response.EventResponse;
import com.incubyte.ticketbooking.dto.response.PagedResponse;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public interface EventService {

    PagedResponse<EventResponse> getEvents(String search, int page, int size);

    PagedResponse<EventResponse> searchEvents(
            String name,
            String venue,
            String category,
            LocalDateTime startDate,
            LocalDateTime endDate,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            int page,
            int size
    );

    EventResponse getEventById(Long id);

    EventResponse createEvent(EventRequest request);

    EventResponse updateEvent(Long id, EventRequest request);

    EventResponse addSeats(Long id, int seats);

    void deleteEvent(Long id);
}
