package com.incubyte.ticketbooking.repository;

import com.incubyte.ticketbooking.entity.Booking;
import com.incubyte.ticketbooking.entity.BookingStatus;
import com.incubyte.ticketbooking.entity.Event;
import com.incubyte.ticketbooking.entity.Role;
import com.incubyte.ticketbooking.entity.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
@ActiveProfiles("test")
class RepositoryIntegrationTest {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private EventRepository eventRepository;

    @Autowired
    private BookingRepository bookingRepository;

    @Test
    void enforcesUniqueEmailOnUsers() {
        userRepository.saveAndFlush(new User("Alice", "alice@example.com", "hash1", Role.USER));

        User duplicate = new User("Alice 2", "alice@example.com", "hash2", Role.USER);
        assertThatThrownBy(() -> userRepository.saveAndFlush(duplicate))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void enforcesUniqueEventCodeOnEvents() {
        eventRepository.saveAndFlush(new Event(
                "EVT-001", "Java Summit", "Bengaluru", "Tech",
                LocalDateTime.now().plusDays(5), new BigDecimal("250.00"), 50
        ));

        Event duplicateCode = new Event(
                "EVT-001", "Another Event", "Pune", "Tech",
                LocalDateTime.now().plusDays(6), new BigDecimal("300.00"), 40
        );
        assertThatThrownBy(() -> eventRepository.saveAndFlush(duplicateCode))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void searchesUpcomingEventsByNameVenueOrCategoryCaseInsensitive() {
        eventRepository.save(new Event(
                "EVT-PAST", "Old Java Summit", "Bengaluru", "Technology",
                LocalDateTime.now().minusDays(2), new BigDecimal("250.00"), 50
        ));
        eventRepository.save(new Event(
                "EVT-JAVA", "Java Summit", "Bengaluru", "Technology",
                LocalDateTime.now().plusDays(5), new BigDecimal("250.00"), 50
        ));
        eventRepository.save(new Event(
                "EVT-JAZZ", "Jazz Night", "Mumbai Arena", "Music",
                LocalDateTime.now().plusDays(7), new BigDecimal("750.00"), 100
        ));

        LocalDateTime now = LocalDateTime.now();
        Page<Event> byName = eventRepository.searchUpcomingEvents(now, "java", PageRequest.of(0, 10));
        Page<Event> byVenue = eventRepository.searchUpcomingEvents(now, "mumbai", PageRequest.of(0, 10));
        Page<Event> byCategory = eventRepository.searchUpcomingEvents(now, "music", PageRequest.of(0, 10));

        assertThat(byName.getContent()).hasSize(1);
        assertThat(byName.getContent().getFirst().getName()).isEqualTo("Java Summit");
        assertThat(byVenue.getContent()).hasSize(1);
        assertThat(byVenue.getContent().getFirst().getVenue()).isEqualTo("Mumbai Arena");
        assertThat(byCategory.getContent()).hasSize(1);
        assertThat(byCategory.getContent().getFirst().getEventCode()).isEqualTo("EVT-JAZZ");
    }

    @Test
    void persistsBookingAndQueriesConfirmedStatus() {
        User user = userRepository.save(new User("Bob", "bob@example.com", "hash", Role.USER));
        Event event = eventRepository.save(new Event(
                "EVT-TDD", "TDD Workshop", "Pune", "Workshop",
                LocalDateTime.now().plusDays(3), new BigDecimal("300.00"), 20
        ));
        Booking booking = bookingRepository.save(new Booking(user, event, 2, new BigDecimal("600.00")));

        List<Booking> userBookings = bookingRepository.findByUserIdOrderByBookingDateTimeDesc(user.getId());

        assertThat(userBookings).hasSize(1);
        assertThat(userBookings.getFirst().getNumberOfTickets()).isEqualTo(2);
        assertThat(userBookings.getFirst().getTotalPrice()).isEqualByComparingTo("600.00");
        assertThat(userBookings.getFirst().getBookingDateTime()).isNotNull();
        assertThat(bookingRepository.existsByEventIdAndStatus(event.getId(), BookingStatus.CONFIRMED)).isTrue();

        booking.cancel();
        bookingRepository.saveAndFlush(booking);

        assertThat(bookingRepository.existsByEventIdAndStatus(event.getId(), BookingStatus.CONFIRMED)).isFalse();
    }
}
