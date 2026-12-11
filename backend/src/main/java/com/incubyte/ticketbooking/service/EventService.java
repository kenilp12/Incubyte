package com.incubyte.ticketbooking.service;

import com.incubyte.ticketbooking.dto.request.EventRequest;
import com.incubyte.ticketbooking.dto.response.EventResponse;
import com.incubyte.ticketbooking.dto.response.PagedResponse;

public interface EventService {

    PagedResponse<EventResponse> getEvents(String search, int page, int size);

    EventResponse getEventById(Long id);

    EventResponse createEvent(EventRequest request);

    EventResponse updateEvent(Long id, EventRequest request);

    void deleteEvent(Long id);
}
