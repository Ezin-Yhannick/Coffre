package com.example.mfa.qr;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.http.server.ServletServerHttpResponse;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.socket.WebSocketHandler;

@ExtendWith(MockitoExtension.class)
class QrHandshakeInterceptorTest {

    @Mock
    private CallerIdentityResolver callerIdentityResolver;

    @Mock
    private QrChallengeService qrChallengeService;

    private QrHandshakeInterceptor interceptor;
    private WebSocketHandler wsHandler;

    @BeforeEach
    void setUp() {
        interceptor = new QrHandshakeInterceptor(callerIdentityResolver, qrChallengeService);
        wsHandler = mock(WebSocketHandler.class);
    }

    @Test
    void rejectsWhenCallerUnauthenticatedWith401() {
        MockHttpServletRequest servletRequest = new MockHttpServletRequest();
        MockHttpServletResponse servletResponse = new MockHttpServletResponse();
        when(callerIdentityResolver.resolveStepToken(servletRequest))
                .thenThrow(new UnauthenticatedCallerException("Missing token"));

        Map<String, Object> attributes = new HashMap<>();
        boolean allowed = interceptor.beforeHandshake(
                new ServletServerHttpRequest(servletRequest),
                new ServletServerHttpResponse(servletResponse),
                wsHandler,
                attributes);

        assertThat(allowed).isFalse();
        assertThat(servletResponse.getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED.value());
        assertThat(attributes).isEmpty();
        verifyNoInteractions(qrChallengeService);
    }

    @Test
    void rejectsWhenChallengeIdInvalidOrMissing() {
        UUID userId = UUID.randomUUID();
        UUID deviceId = UUID.randomUUID();
        MockHttpServletRequest servletRequest = new MockHttpServletRequest();
        servletRequest.setParameter("challengeId", "not-a-uuid");
        MockHttpServletResponse servletResponse = new MockHttpServletResponse();
        when(callerIdentityResolver.resolveStepToken(servletRequest)).thenReturn(new CallerIdentity(userId, deviceId));

        Map<String, Object> attributes = new HashMap<>();
        boolean allowed = interceptor.beforeHandshake(
                new ServletServerHttpRequest(servletRequest),
                new ServletServerHttpResponse(servletResponse),
                wsHandler,
                attributes);

        assertThat(allowed).isFalse();
        assertThat(servletResponse.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST.value());
        assertThat(attributes).isEmpty();
        verifyNoInteractions(qrChallengeService);
    }

    @Test
    void rejectsWithSameResponseWhenStatusOfThrowsInvalidQrChallengeExceptionForDifferentDevice() {
        UUID userId = UUID.randomUUID();
        UUID otherDeviceId = UUID.randomUUID();
        UUID challengeId = UUID.randomUUID();
        MockHttpServletRequest servletRequest = new MockHttpServletRequest();
        servletRequest.setParameter("challengeId", challengeId.toString());
        MockHttpServletResponse servletResponse = new MockHttpServletResponse();

        when(callerIdentityResolver.resolveStepToken(servletRequest))
                .thenReturn(new CallerIdentity(userId, otherDeviceId));
        when(qrChallengeService.statusOf(challengeId, userId, otherDeviceId))
                .thenThrow(new InvalidQrChallengeException("Invalid or expired QR challenge"));

        Map<String, Object> attributes = new HashMap<>();
        boolean allowed = interceptor.beforeHandshake(
                new ServletServerHttpRequest(servletRequest),
                new ServletServerHttpResponse(servletResponse),
                wsHandler,
                attributes);

        assertThat(allowed).isFalse();
        assertThat(servletResponse.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST.value());
        assertThat(attributes).isEmpty();
    }

    @Test
    void acceptsNominalHandshakeAndPopulatesAttributes() {
        UUID userId = UUID.randomUUID();
        UUID deviceId = UUID.randomUUID();
        UUID challengeId = UUID.randomUUID();
        MockHttpServletRequest servletRequest = new MockHttpServletRequest();
        servletRequest.setParameter("challengeId", challengeId.toString());
        MockHttpServletResponse servletResponse = new MockHttpServletResponse();

        when(callerIdentityResolver.resolveStepToken(servletRequest)).thenReturn(new CallerIdentity(userId, deviceId));
        when(qrChallengeService.statusOf(challengeId, userId, deviceId)).thenReturn(QrStatus.PENDING);

        Map<String, Object> attributes = new HashMap<>();
        boolean allowed = interceptor.beforeHandshake(
                new ServletServerHttpRequest(servletRequest),
                new ServletServerHttpResponse(servletResponse),
                wsHandler,
                attributes);

        assertThat(allowed).isTrue();
        assertThat(attributes)
                .containsEntry(QrHandshakeInterceptor.ATTR_CHALLENGE_ID, challengeId)
                .containsEntry(QrHandshakeInterceptor.ATTR_USER_ID, userId)
                .containsEntry(QrHandshakeInterceptor.ATTR_DEVICE_ID, deviceId);
    }
}
