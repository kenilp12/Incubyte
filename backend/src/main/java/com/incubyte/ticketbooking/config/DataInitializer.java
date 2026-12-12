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
                            "EVT-CRAFT-2027",
                            "Software Craftsmanship Summit 2027",
                            "Pune Convention Center",
                            "Conference",
                            LocalDateTime.now().plusDays(30).withHour(10).withMinute(0).withSecond(0).withNano(0),
                            new BigDecimal("799.00"),
                            120
                    ),
                    new Event(
                            "EVT-SPRING-2027",
                            "Spring & Postgres Live Workshop",
                            "Bengaluru Tech Park",
                            "Workshop",
                            LocalDateTime.now().plusDays(45).withHour(14).withMinute(0).withSecond(0).withNano(0),
                            new BigDecimal("499.00"),
                            60
                    ),
                    new Event(
                            "EVT-INDIE-2027",
                            "Indie Acoustic Evening",
                            "Mumbai Amphitheatre",
                            "Music",
                            LocalDateTime.now().plusDays(18).withHour(19).withMinute(30).withSecond(0).withNano(0),
                            new BigDecimal("350.00"),
                            200
                    )
            ));
        }
    }
}
