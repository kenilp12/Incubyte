package com.incubyte.ticketbooking.config;

import com.incubyte.ticketbooking.entity.Role;
import com.incubyte.ticketbooking.entity.User;
import com.incubyte.ticketbooking.repository.EventRepository;
import com.incubyte.ticketbooking.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DataInitializerUnitTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private EventRepository eventRepository;

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    @Test
    void createsAdminAccountFromEnvironmentVariablesWithBCryptHash() {
        when(userRepository.findByEmail("ops-admin@eventpass.com")).thenReturn(Optional.empty());
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        DataInitializer initializer = new DataInitializer(
                userRepository, eventRepository, passwordEncoder,
                false, "Platform Admin", " Ops-Admin@EventPass.com ", "SuperSecretAdmin99!"
        );

        initializer.run();

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        User saved = captor.getValue();
        assertThat(saved.getName()).isEqualTo("Platform Admin");
        assertThat(saved.getEmail()).isEqualTo("ops-admin@eventpass.com");
        assertThat(saved.getRole()).isEqualTo(Role.ADMIN);
        assertThat(saved.getPassword()).isNotEqualTo("SuperSecretAdmin99!");
        assertThat(passwordEncoder.matches("SuperSecretAdmin99!", saved.getPassword())).isTrue();
    }

    @Test
    void neverPromotesExistingPublicUserToAdmin() {
        User existingUser = new User("Regular Alice", "alice@eventpass.com", "hashed", Role.USER);
        when(userRepository.findByEmail("alice@eventpass.com")).thenReturn(Optional.of(existingUser));

        DataInitializer initializer = new DataInitializer(
                userRepository, eventRepository, passwordEncoder,
                false, "Admin", "alice@eventpass.com", "StrongAdminPass!"
        );

        initializer.run();

        assertThat(existingUser.getRole()).isEqualTo(Role.USER);
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void skipsAdminCreationWhenAlreadyExistsAsAdmin() {
        User existingAdmin = new User("Existing Admin", "admin@eventpass.com", "hashed", Role.ADMIN);
        when(userRepository.findByEmail("admin@eventpass.com")).thenReturn(Optional.of(existingAdmin));

        DataInitializer initializer = new DataInitializer(
                userRepository, eventRepository, passwordEncoder,
                false, "Admin", "admin@eventpass.com", "StrongAdminPass!"
        );

        initializer.run();

        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void rejectsTooShortAdminPasswordWithoutExposingOrSaving() {
        DataInitializer initializer = new DataInitializer(
                userRepository, eventRepository, passwordEncoder,
                false, "Admin", "admin@eventpass.com", "123"
        );

        assertThatThrownBy(initializer::run)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("at least 6 characters");
        verifyNoInteractions(userRepository);
    }
}
