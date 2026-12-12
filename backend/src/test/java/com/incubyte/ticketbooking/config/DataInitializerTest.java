package com.incubyte.ticketbooking.config;

import com.incubyte.ticketbooking.entity.Role;
import com.incubyte.ticketbooking.entity.User;
import com.incubyte.ticketbooking.repository.EventRepository;
import com.incubyte.ticketbooking.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {
        "app.seed.enabled=true"
})
@ActiveProfiles("test")
class DataInitializerTest {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private EventRepository eventRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void doesNotCreateHardcodedDefaultAdminWhenAdminPropertiesUnset() {
        assertThat(userRepository.findByEmail("admin@eventpass.com")).isEmpty();
        assertThat(userRepository.findAll())
                .noneMatch(user -> user.getRole() == Role.ADMIN);
        assertThat(eventRepository.count()).isEqualTo(3);
    }
}
