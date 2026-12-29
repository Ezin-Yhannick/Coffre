package com.example.mfa.qr;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.example.mfa.auth.SessionService;
import com.example.mfa.auth.SessionTokens;
import com.example.mfa.common.ApiException;
import com.example.mfa.user.User;
import com.example.mfa.user.UserRepository;
import java.lang.reflect.Method;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@ExtendWith(MockitoExtension.class)
class SessionQrTokenIssuerTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private SessionService sessionService;

    @InjectMocks
    private SessionQrTokenIssuer issuer;

    @Test
    void issueForThrowsWhenUserNotFound() {
        UUID userId = UUID.randomUUID();
        UUID deviceId = UUID.randomUUID();
        when(userRepository.findById(userId)).thenReturn(Optional.empty());

        assertThrows(IllegalStateException.class, () -> issuer.issueFor(userId, deviceId));
        verifyNoInteractions(sessionService);
    }

    @Test
    void issueForThrowsAccountLockedApiExceptionWhenUserIsLocked() {
        UUID userId = UUID.randomUUID();
        UUID deviceId = UUID.randomUUID();
        User user = new User("a@b.com", "Koffi", "Adjovi", "hash");
        user.setLockedUntil(Instant.now().plusSeconds(300));
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        ApiException ex = assertThrows(ApiException.class, () -> issuer.issueFor(userId, deviceId));
        assertEquals(HttpStatus.LOCKED, ex.getStatus());
        assertEquals("ACCOUNT_LOCKED", ex.getCode());
        verifyNoInteractions(sessionService);
    }

    @Test
    void issueForRequiresNewTransactionPropagation() throws NoSuchMethodException {
        Method method = SessionQrTokenIssuer.class.getMethod("issueFor", UUID.class, UUID.class);
        Transactional transactional = method.getAnnotation(Transactional.class);

        assertNotNull(transactional);
        assertEquals(Propagation.REQUIRES_NEW, transactional.propagation());
    }

    @Test
    void issueForCreatesSessionAndReturnsTokenPair() {
        UUID userId = UUID.randomUUID();
        UUID deviceId = UUID.randomUUID();
        User user = new User("a@b.com", "Koffi", "Adjovi", "hash");
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(sessionService.create(user, deviceId)).thenReturn(new SessionTokens("access-jwt", "refresh-jwt"));

        TokenPair result = issuer.issueFor(userId, deviceId);

        assertEquals(new TokenPair("access-jwt", "refresh-jwt"), result);
        verify(sessionService).create(user, deviceId);
    }
}
