package com.incubyte.ticketbooking.config;

import com.incubyte.ticketbooking.entity.Event;
import com.incubyte.ticketbooking.entity.Role;
import com.incubyte.ticketbooking.entity.User;
import com.incubyte.ticketbooking.repository.EventRepository;
import com.incubyte.ticketbooking.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Component
public class DataInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    private final UserRepository userRepository;
    private final EventRepository eventRepository;
    private final PasswordEncoder passwordEncoder;
    private final boolean seedEnabled;
    private final String adminName;
    private final String adminEmail;
    private final String adminPassword;

    public DataInitializer(
            UserRepository userRepository,
            EventRepository eventRepository,
            PasswordEncoder passwordEncoder,
            @Value("${app.seed.enabled:false}") boolean seedEnabled,
            @Value("${app.admin.name:EventPass Admin}") String adminName,
            @Value("${app.admin.email:}") String adminEmail,
            @Value("${app.admin.password:}") String adminPassword
    ) {
        this.userRepository = userRepository;
        this.eventRepository = eventRepository;
        this.passwordEncoder = passwordEncoder;
        this.seedEnabled = seedEnabled;
        this.adminName = adminName;
        this.adminEmail = adminEmail;
        this.adminPassword = adminPassword;
    }

    @Override
    public void run(String... args) {
        initializeAdminIfConfigured();
        seedSampleEventsIfEnabled();
    }

    private void initializeAdminIfConfigured() {
        boolean hasEmail = adminEmail != null && !adminEmail.isBlank();
        boolean hasPassword = adminPassword != null && !adminPassword.isBlank();
        if (!hasEmail && !hasPassword) {
            return;
        }
        if (!hasEmail || !hasPassword) {
            log.warn("Both ADMIN_EMAIL and ADMIN_PASSWORD must be provided to create an initial admin account.");
            return;
        }
        if (adminPassword.length() < 6) {
            throw new IllegalStateException("ADMIN_PASSWORD must be at least 6 characters long");
        }

        String normalizedEmail = adminEmail.trim().toLowerCase();
        Optional<User> existing = userRepository.findByEmail(normalizedEmail);
        if (existing.isPresent()) {
            if (existing.get().getRole() != Role.ADMIN) {
                log.warn("Configured ADMIN_EMAIL belongs to an existing USER account; refusing automatic role promotion.");
            }
            return;
        }

        String displayName = (adminName == null || adminName.isBlank()) ? "EventPass Admin" : adminName.trim();
        User admin = new User(
                displayName,
                normalizedEmail,
                passwordEncoder.encode(adminPassword),
                Role.ADMIN
        );
        userRepository.save(admin);
        log.info("Initialized initial administrator account from environment configuration.");
    }

    private void seedSampleEventsIfEnabled() {
        if (!seedEnabled || eventRepository.count() > 0) {
            return;
        }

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
