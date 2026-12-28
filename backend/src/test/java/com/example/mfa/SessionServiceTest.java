package com.example.mfa;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

import com.example.mfa.auth.*;
import com.example.mfa.common.ApiException;
import com.example.mfa.user.User;
import com.example.mfa.user.UserRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class SessionServiceTest {

    private final JwtService jwt = new JwtService("test-secret-test-secret-test-secret-123", 15);
    private final Map<String, RefreshToken> store = new HashMap<>();
    private RefreshTokenRepository tokens;
    private UserRepository users;
    private SessionService service;
    private User user;
    private UUID userId;

    @BeforeEach
    void setUp() {
        tokens = mock(RefreshTokenRepository.class);
        users = mock(UserRepository.class);
        userId = UUID.randomUUID();
        user = new User("a@b.com", "Koffi", "Adjovi", "hash");
        ReflectionTestUtils.setField(user, "id", userId);

        when(tokens.save(any(RefreshToken.class))).thenAnswer(inv -> {
            RefreshToken t = inv.getArgument(0);
            store.put(t.getTokenHash(), t);
            return t;
        });
        when(tokens.findByTokenHash(anyString()))
            .thenAnswer(inv -> Optional.ofNullable(store.get((String) inv.getArgument(0))));
        when(users.findById(userId)).thenReturn(Optional.of(user));

        service = new SessionService(tokens, users, jwt, 7);
    }

    @Test
    void createStoresOnlyTheHashOfTheRefreshToken() {
        SessionTokens s = service.create(user);

        assertFalse(store.containsKey(s.refreshToken()));
        assertEquals(1, store.size());
        assertEquals(64, store.keySet().iterator().next().length()); // SHA-256 en hexadécimal
        assertEquals("access", jwt.parse(s.accessToken()).get("typ", String.class));
    }

    @Test
    void refreshRotatesTheToken() {
        SessionTokens first = service.create(user);
        SessionTokens second = service.refresh(first.refreshToken());

        assertNotEquals(first.refreshToken(), second.refreshToken());
        assertTrue(store.get(sha256(first.refreshToken())).isRevoked());
        assertFalse(store.get(sha256(second.refreshToken())).isRevoked());
    }

    @Test
    void reusingAnOldRefreshTokenRevokesEverything() {
        SessionTokens first = service.create(user);
        service.refresh(first.refreshToken());

        ApiException e = assertThrows(ApiException.class, () -> service.refresh(first.refreshToken()));
        assertEquals("REFRESH_REUSED", e.getCode());
        verify(tokens).revokeAllByUserId(userId);
    }

    @Test
    void unknownRefreshTokenIsRejected() {
        ApiException e = assertThrows(ApiException.class, () -> service.refresh("inconnu"));
        assertEquals("REFRESH_INVALID", e.getCode());
    }

    @Test
    void logoutRevokesTheToken() {
        SessionTokens s = service.create(user);
        service.logout(s.refreshToken());
        assertTrue(store.get(sha256(s.refreshToken())).isRevoked());
    }

    @Test
    void createWithDeviceIdStoresDeviceIdInRefreshTokenAndAccessToken() {
        UUID deviceId = UUID.randomUUID();
        SessionTokens s = service.create(user, deviceId);

        assertEquals(deviceId, JwtService.deviceIdOf(jwt.parse(s.accessToken())));
        assertEquals(deviceId, store.get(sha256(s.refreshToken())).getDeviceId());
    }

    @Test
    void refreshPreservesDeviceId() {
        UUID deviceId = UUID.randomUUID();
        SessionTokens first = service.create(user, deviceId);
        SessionTokens second = service.refresh(first.refreshToken());

        assertEquals(deviceId, JwtService.deviceIdOf(jwt.parse(second.accessToken())));
        assertEquals(deviceId, store.get(sha256(second.refreshToken())).getDeviceId());
    }

    private static String sha256(String token) {
        try {
            return HexFormat.of().formatHex(
                MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
