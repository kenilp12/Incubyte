package com.incubyte.ticketbooking.config;

import com.incubyte.ticketbooking.entity.Event;
import com.incubyte.ticketbooking.entity.Role;
import com.incubyte.ticketbooking.entity.User;
import com.incubyte.ticketbooking.repository.EventRepository;
import com.incubyte.ticketbooking.repository.UserRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Component
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true")
public class DataInitializer implements CommandLineRunner {

    private final UserRepository userRepository;
    private final EventRepository eventRepository;
    private final PasswordEncoder passwordEncoder;

    public DataInitializer(
            UserRepository userRepository,
            EventRepository eventRepository,
            PasswordEncoder passwordEncoder
    ) {
        this.userRepository = userRepository;
        this.eventRepository = eventRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        if (!userRepository.existsByEmail("admin@eventpass.com")) {
            User admin = new User(
                    "EventPass Admin",
                    "admin@eventpass.com",
                    passwordEncoder.encode("Admin@123"),
                    Role.ADMIN
            );
            userRepository.save(admin);
        }

        if (eventRepository.count() == 0) {
            eventRepository.saveAll(List.of(
                    new Event(
                            "Software Craftsmanship Summit 2027",
                            "Deep-dive sessions on TDD, refactoring, and clean architecture with industry practitioners.",
                            "Pune Convention Center",
                            LocalDateTime.now().plusDays(30).withHour(10).withMinute(0).withSecond(0).withNano(0),
                            120,
                            new BigDecimal("799.00")
                    ),
                    new Event(
                            "Spring & Postgres Live Workshop",
                            "Hands-on workshop covering JPA performance, transactional locking, and REST API testing.",
                            "Bengaluru Tech Park",
                            LocalDateTime.now().plusDays(45).withHour(14).withMinute(0).withSecond(0).withNano(0),
                            60,
                            new BigDecimal("499.00")
                    ),
                    new Event(
                            "Indie Acoustic Evening",
                            "An intimate evening of live acoustic performances under the stars.",
                            "Mumbai Amphitheatre",
                            LocalDateTime.now().plusDays(18).withHour(19).withMinute(30).withSecond(0).withNano(0),
                            200,
                            new BigDecimal("350.00")
                    )
            ));
        }
    }
}
