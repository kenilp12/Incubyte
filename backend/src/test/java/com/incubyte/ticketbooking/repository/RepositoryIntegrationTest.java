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
    void searchesEventsByTitleOrVenueCaseInsensitive() {
        eventRepository.save(new Event("Java Summit", "Tech", "Bengaluru", LocalDateTime.now().plusDays(5), 50, new BigDecimal("250.00")));
        eventRepository.save(new Event("Jazz Night", "Music", "Mumbai Arena", LocalDateTime.now().plusDays(7), 100, new BigDecimal("750.00")));

        Page<Event> byTitle = eventRepository.findByTitleContainingIgnoreCaseOrVenueContainingIgnoreCase(
                "java", "java", PageRequest.of(0, 10));
        Page<Event> byVenue = eventRepository.findByTitleContainingIgnoreCaseOrVenueContainingIgnoreCase(
                "mumbai", "mumbai", PageRequest.of(0, 10));

        assertThat(byTitle.getContent()).hasSize(1);
        assertThat(byTitle.getContent().getFirst().getTitle()).isEqualTo("Java Summit");
        assertThat(byVenue.getContent()).hasSize(1);
        assertThat(byVenue.getContent().getFirst().getVenue()).isEqualTo("Mumbai Arena");
    }

    @Test
    void persistsBookingAndQueriesConfirmedStatus() {
        User user = userRepository.save(new User("Bob", "bob@example.com", "hash", Role.USER));
        Event event = eventRepository.save(new Event("TDD Workshop", "Hands-on", "Pune", LocalDateTime.now().plusDays(3), 20, new BigDecimal("300.00")));
        Booking booking = bookingRepository.save(new Booking(user, event, 2, new BigDecimal("600.00")));

        List<Booking> userBookings = bookingRepository.findByUserIdOrderByCreatedAtDesc(user.getId());

        assertThat(userBookings).hasSize(1);
        assertThat(userBookings.getFirst().getBookingReference()).startsWith("BK-");
        assertThat(bookingRepository.existsByEventIdAndStatus(event.getId(), BookingStatus.CONFIRMED)).isTrue();

        booking.cancel();
        bookingRepository.saveAndFlush(booking);

        assertThat(bookingRepository.existsByEventIdAndStatus(event.getId(), BookingStatus.CONFIRMED)).isFalse();
    }
}
