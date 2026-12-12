package com.incubyte.ticketbooking.repository;

import com.incubyte.ticketbooking.entity.Booking;
import com.incubyte.ticketbooking.entity.BookingStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BookingRepository extends JpaRepository<Booking, Long> {

    @EntityGraph(attributePaths = {"event", "user"})
    List<Booking> findByUserIdOrderByBookingDateTimeDesc(Long userId);

    @EntityGraph(attributePaths = {"event", "user"})
    List<Booking> findByEventIdOrderByBookingDateTimeDesc(Long eventId);

    @EntityGraph(attributePaths = {"event", "user"})
    List<Booking> findAllByOrderByBookingDateTimeDesc();

    @EntityGraph(attributePaths = {"event", "user"})
    Optional<Booking> findWithDetailsById(Long id);

    boolean existsByEventIdAndStatus(Long eventId, BookingStatus status);

    void deleteByEventId(Long eventId);
}
