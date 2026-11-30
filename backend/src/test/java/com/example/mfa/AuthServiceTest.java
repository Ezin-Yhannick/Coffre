package com.example.mfa;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.example.mfa.auth.*;
import com.example.mfa.common.ApiException;
import com.example.mfa.user.User;
import com.example.mfa.user.UserRepository;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

class AuthServiceTest {

    private final PasswordEncoder encoder = Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8();
    private final JwtService jwt = new JwtService("test-secret-test-secret-test-secret-123");
    private UserRepository users;
    private AuthService service;

    @BeforeEach
    void setUp() {
        users = mock(UserRepository.class);
        when(users.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));
        service = new AuthService(users, encoder, jwt);
    }

    @Test
    void registerRejectsWeakPassword() {
        ApiException e = assertThrows(ApiException.class,
            () -> service.register(new RegisterRequest("a@b.com", "faible", "Koffi", "Adjovi")));
        assertEquals("WEAK_PASSWORD", e.getCode());
    }

    @Test
    void registerRejectsExistingEmail() {
        when(users.existsByEmailIgnoreCase("a@b.com")).thenReturn(true);
        ApiException e = assertThrows(ApiException.class,
            () -> service.register(new RegisterRequest("a@b.com", "MotDePasse2026!", "Koffi", "Adjovi")));
        assertEquals(HttpStatus.CONFLICT, e.getStatus());
    }

    @Test
    void registerHashesPasswordAndReturnsOtpStep() {
        StepResponse res = service.register(new RegisterRequest("A@B.com", "MotDePasse2026!", "Koffi", "Adjovi"));
        assertEquals(Step.OTP, res.nextStep());
        verify(users).save(argThat(u -> u.getEmail().equals("a@b.com")
            && !u.getPasswordHash().contains("MotDePasse2026!")
            && encoder.matches("MotDePasse2026!", u.getPasswordHash())));
    }

    @Test
    void loginWithUnknownEmailGivesGenericError() {
        when(users.findByEmailIgnoreCase("x@y.com")).thenReturn(Optional.empty());
        ApiException e = assertThrows(ApiException.class, () -> service.login(new LoginRequest("x@y.com", "nimportequoi")));
        assertEquals("INVALID_CREDENTIALS", e.getCode());
    }

    @Test
    void loginLocksAccountAfterFiveFailures() {
        User user = new User("a@b.com", "Koffi", "Adjovi", encoder.encode("MotDePasse2026!"));
        when(users.findByEmailIgnoreCase("a@b.com")).thenReturn(Optional.of(user));

        for (int i = 0; i < 5; i++) {
            assertThrows(ApiException.class, () -> service.login(new LoginRequest("a@b.com", "mauvais")));
        }
        assertTrue(user.isLocked());
        ApiException e = assertThrows(ApiException.class,
            () -> service.login(new LoginRequest("a@b.com", "MotDePasse2026!")));
        assertEquals(HttpStatus.LOCKED, e.getStatus());
    }

    @Test
    void loginSuccessResetsCounterAndReturnsOtpStep() {
        User user = new User("a@b.com", "Koffi", "Adjovi", encoder.encode("MotDePasse2026!"));
        user.setFailedAttempts(3);
        when(users.findByEmailIgnoreCase("a@b.com")).thenReturn(Optional.of(user));

        StepResponse res = service.login(new LoginRequest("a@b.com", "MotDePasse2026!"));
        assertEquals(Step.OTP, res.nextStep());
        assertEquals(0, user.getFailedAttempts());
    }
}
