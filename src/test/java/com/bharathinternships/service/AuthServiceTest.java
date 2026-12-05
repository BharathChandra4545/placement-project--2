package com.bharathinternships.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.sql.SQLException;

import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.bharathinternships.dto.RegisterRequest;
import com.bharathinternships.entity.User;
import com.bharathinternships.exception.DuplicateEmailException;
import com.bharathinternships.repository.UserRepository;

class AuthServiceTest {

    @Test
    void mapsOnlyEmailUniqueConstraintViolationsToDuplicateEmail() {
        DataIntegrityViolationException persistenceException = new DataIntegrityViolationException(
                "Unique email violation",
                new ConstraintViolationException(
                        "Unique email violation",
                        new SQLException("duplicate key", "23505"),
                        "insert into users",
                        "uk_users_email"));
        AuthService service = serviceThatFailsToSave(persistenceException);

        assertThatThrownBy(() -> service.register(validRequest()))
                .isInstanceOf(DuplicateEmailException.class);
    }

    @Test
    void propagatesUnrelatedDataIntegrityViolations() {
        DataIntegrityViolationException persistenceException =
                new DataIntegrityViolationException("Unexpected database constraint");
        AuthService service = serviceThatFailsToSave(persistenceException);

        assertThatThrownBy(() -> service.register(validRequest()))
                .isSameAs(persistenceException);
    }

    private static AuthService serviceThatFailsToSave(DataIntegrityViolationException exception) {
        UserRepository userRepository = mock(UserRepository.class);
        PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
        AuthenticationManager authenticationManager = mock(AuthenticationManager.class);
        when(userRepository.existsByEmailIgnoreCase("student@example.com")).thenReturn(false);
        when(passwordEncoder.encode("secure-password")).thenReturn("encoded-password");
        doThrow(exception).when(userRepository).saveAndFlush(any(User.class));
        return new AuthService(userRepository, passwordEncoder, authenticationManager);
    }

    private static RegisterRequest validRequest() {
        return new RegisterRequest(
                "Test Student",
                "student@example.com",
                "secure-password",
                "secure-password");
    }
}
