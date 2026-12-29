package com.example.mfa;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.example.mfa.audit.AuditEvent;
import com.example.mfa.audit.AuditService;
import com.example.mfa.auth.SessionService;
import com.example.mfa.common.ApiException;
import com.example.mfa.user.*;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

class UserServiceTest {

    private final PasswordEncoder encoder = Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8();
    private UserRepository users;
    private SessionService sessions;
    private AuditService audit;
    private UserService service;
    private User user;
    private UUID userId;
    private UUID deviceId;

    @BeforeEach
    void setUp() {
        users = mock(UserRepository.class);
        sessions = mock(SessionService.class);
        audit = mock(AuditService.class);
        userId = UUID.randomUUID();
        deviceId = UUID.randomUUID();
        user = new User("a@b.com", "Koffi", "Adjovi", encoder.encode("MotDePasse2026!"));
        ReflectionTestUtils.setField(user, "id", userId);
        when(users.findById(userId)).thenReturn(Optional.of(user));
        when(users.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));
        service = new UserService(users, encoder, sessions, audit);
    }

    @Test
    void profileDoesNotExposeEmailChangeOrSecrets() {
        ProfileResponse p = service.updateProfile(userId, new UpdateProfileRequest(" Yao ", "Mensah", "+229 97 00 00 00"));
        assertEquals("Yao", p.firstName());
        assertEquals("a@b.com", p.email()); // l'email ne change pas
    }

    @Test
    void changePasswordRejectsWrongCurrentPassword() {
        ApiException e = assertThrows(ApiException.class,
            () -> service.changePassword(userId, deviceId, new ChangePasswordRequest("mauvais", "NouveauMdp2026!"), "192.0.2.1"));
        assertEquals("INVALID_CURRENT_PASSWORD", e.getCode());
        verify(sessions, never()).logoutAll(any());
        verifyNoInteractions(audit);
    }

    @Test
    void changePasswordRejectsWeakNewPassword() {
        ApiException e = assertThrows(ApiException.class,
            () -> service.changePassword(userId, deviceId, new ChangePasswordRequest("MotDePasse2026!", "faible"), "192.0.2.1"));
        assertEquals("WEAK_PASSWORD", e.getCode());
    }

    @Test
    void changePasswordRejectsSamePassword() {
        ApiException e = assertThrows(ApiException.class,
            () -> service.changePassword(userId, deviceId, new ChangePasswordRequest("MotDePasse2026!", "MotDePasse2026!"), "192.0.2.1"));
        assertEquals("SAME_PASSWORD", e.getCode());
    }

    @Test
    void changePasswordHashesNewPasswordRevokesAllSessionsAndLogsAuditWithDeviceId() {
        service.changePassword(userId, deviceId, new ChangePasswordRequest("MotDePasse2026!", "NouveauMdp2026!"), "192.0.2.1");

        assertTrue(encoder.matches("NouveauMdp2026!", user.getPasswordHash()));
        verify(sessions).logoutAll(userId);
        verify(audit).log(userId, deviceId, AuditEvent.PASSWORD_CHANGED, "192.0.2.1", null);
    }
}
