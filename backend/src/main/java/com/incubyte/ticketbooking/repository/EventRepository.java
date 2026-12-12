package com.incubyte.ticketbooking.repository;

import com.incubyte.ticketbooking.entity.Event;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Optional;

public interface EventRepository extends JpaRepository<Event, Long>, JpaSpecificationExecutor<Event> {

    Optional<Event> findByEventCode(String eventCode);

    boolean existsByEventCode(String eventCode);

    Page<Event> findByEventDateTimeAfter(LocalDateTime now, Pageable pageable);

    @Query("""
            SELECT e FROM Event e
            WHERE e.eventDateTime > :now
              AND (
                LOWER(e.name) LIKE LOWER(CONCAT('%', :term, '%'))
                OR LOWER(e.venue) LIKE LOWER(CONCAT('%', :term, '%'))
                OR LOWER(e.category) LIKE LOWER(CONCAT('%', :term, '%'))
              )
            """)
    Page<Event> searchUpcomingEvents(
            @Param("now") LocalDateTime now,
            @Param("term") String term,
            Pageable pageable
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT e FROM Event e WHERE e.id = :id")
    Optional<Event> findByIdForUpdate(@Param("id") Long id);
}
