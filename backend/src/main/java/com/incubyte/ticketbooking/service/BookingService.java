package com.incubyte.ticketbooking.service;

import com.incubyte.ticketbooking.dto.request.BookingRequest;
import com.incubyte.ticketbooking.dto.response.BookingResponse;

import java.util.List;

public interface BookingService {

    BookingResponse createBooking(String userEmail, BookingRequest request);

    List<BookingResponse> getMyBookings(String userEmail);

    BookingResponse getBookingById(Long bookingId, String requesterEmail);

    BookingResponse cancelBooking(Long bookingId, String requesterEmail);

    List<BookingResponse> getAllBookings(Long eventId);
}
