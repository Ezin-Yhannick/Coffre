package com.example.mfa.qr;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

@ExtendWith(MockitoExtension.class)
class QrWebSocketHandlerTest {

    @Mock
    private QrChallengeService qrChallengeService;

    @Mock
    private QrTokenIssuer tokenIssuer;

    private ObjectMapper objectMapper;
    private QrWebSocketHandler handler;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        handler = new QrWebSocketHandler(qrChallengeService, tokenIssuer, objectMapper);
    }

    @Test
    void deniedDecisionSendsDeniedWithoutTokensAndClosesSession() throws Exception {
        UUID challengeId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID deviceId = UUID.randomUUID();
        WebSocketSession session = openSession(challengeId, userId, deviceId);
        when(qrChallengeService.statusOf(challengeId, userId, deviceId)).thenReturn(QrStatus.PENDING);

        handler.afterConnectionEstablished(session);
        handler.onQrDecision(new QrDecisionEvent(challengeId, userId, QrStatus.DENIED));

        JsonNode body = captureSentJson(session);
        assertThat(body.get("status").asText()).isEqualTo("DENIED");
        assertThat(body.has("accessToken")).isFalse();
        assertThat(body.has("refreshToken")).isFalse();
        verify(session).close(CloseStatus.NORMAL);
        verifyNoInteractions(tokenIssuer);
    }

    @Test
    void approvedDecisionWhenConsumedIssuesTokensAndClosesSession() throws Exception {
        UUID challengeId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID deviceId = UUID.randomUUID();
        WebSocketSession session = openSession(challengeId, userId, deviceId);
        when(qrChallengeService.statusOf(challengeId, userId, deviceId)).thenReturn(QrStatus.PENDING);
        when(qrChallengeService.consumeApproved(challengeId, userId, deviceId)).thenReturn(true);
        when(tokenIssuer.issueFor(userId, deviceId))
                .thenReturn(new TokenPair("access-123", "refresh-456"));

        handler.afterConnectionEstablished(session);
        handler.onQrDecision(new QrDecisionEvent(challengeId, userId, QrStatus.APPROVED));

        verify(qrChallengeService).consumeApproved(challengeId, userId, deviceId);
        verify(tokenIssuer).issueFor(userId, deviceId);
        JsonNode body = captureSentJson(session);
        assertThat(body.get("status").asText()).isEqualTo("APPROVED");
        assertThat(body.get("accessToken").asText()).isEqualTo("access-123");
        assertThat(body.get("refreshToken").asText()).isEqualTo("refresh-456");
        verify(session).close(CloseStatus.NORMAL);
    }

    @Test
    void approvedDecisionWhenConsumeApprovedFalseSendsErrorAndDoesNotCallIssuer() throws Exception {
        UUID challengeId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID deviceId = UUID.randomUUID();
        WebSocketSession session = openSession(challengeId, userId, deviceId);
        when(qrChallengeService.statusOf(challengeId, userId, deviceId)).thenReturn(QrStatus.PENDING);
        when(qrChallengeService.consumeApproved(challengeId, userId, deviceId)).thenReturn(false);

        handler.afterConnectionEstablished(session);
        handler.onQrDecision(new QrDecisionEvent(challengeId, userId, QrStatus.APPROVED));

        verify(qrChallengeService).consumeApproved(challengeId, userId, deviceId);
        verifyNoInteractions(tokenIssuer);
        JsonNode body = captureSentJson(session);
        assertThat(body.get("status").asText()).isEqualTo("ERROR");
        assertThat(body.has("accessToken")).isFalse();
        assertThat(body.has("refreshToken")).isFalse();
        verify(session).close(CloseStatus.NORMAL);
    }

    @Test
    void approvedDecisionWhenTokenIssuerThrowsSendsErrorWithoutTokens() throws Exception {
        UUID challengeId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID deviceId = UUID.randomUUID();
        WebSocketSession session = openSession(challengeId, userId, deviceId);
        when(qrChallengeService.statusOf(challengeId, userId, deviceId)).thenReturn(QrStatus.PENDING);
        when(qrChallengeService.consumeApproved(challengeId, userId, deviceId)).thenReturn(true);
        when(tokenIssuer.issueFor(userId, deviceId)).thenThrow(new IllegalStateException("secret-error"));

        handler.afterConnectionEstablished(session);
        handler.onQrDecision(new QrDecisionEvent(challengeId, userId, QrStatus.APPROVED));

        JsonNode body = captureSentJson(session);
        assertThat(body.get("status").asText()).isEqualTo("ERROR");
        assertThat(body.has("accessToken")).isFalse();
        assertThat(body.has("refreshToken")).isFalse();
        verify(session).close(CloseStatus.NORMAL);
    }

    @Test
    void decisionAlreadyMadeOnConnectionIsProcessedImmediately() throws Exception {
        UUID challengeId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID deviceId = UUID.randomUUID();
        WebSocketSession session = openSession(challengeId, userId, deviceId);
        when(qrChallengeService.statusOf(challengeId, userId, deviceId)).thenReturn(QrStatus.APPROVED);
        when(qrChallengeService.consumeApproved(challengeId, userId, deviceId)).thenReturn(true);
        when(tokenIssuer.issueFor(userId, deviceId))
                .thenReturn(new TokenPair("acc-early", "ref-early"));

        handler.afterConnectionEstablished(session);

        verify(qrChallengeService).consumeApproved(challengeId, userId, deviceId);
        JsonNode body = captureSentJson(session);
        assertThat(body.get("status").asText()).isEqualTo("APPROVED");
        assertThat(body.get("accessToken").asText()).isEqualTo("acc-early");
        assertThat(body.get("refreshToken").asText()).isEqualTo("ref-early");
        verify(session).close(CloseStatus.NORMAL);
    }

    @Test
    void sweepExpiredSendsExpiredAndClosesSession() throws Exception {
        UUID challengeId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID deviceId = UUID.randomUUID();
        WebSocketSession session = openSession(challengeId, userId, deviceId);
        when(qrChallengeService.statusOf(challengeId, userId, deviceId))
                .thenReturn(QrStatus.PENDING, QrStatus.EXPIRED);

        handler.afterConnectionEstablished(session);
        handler.sweepExpired();

        JsonNode body = captureSentJson(session);
        assertThat(body.get("status").asText()).isEqualTo("EXPIRED");
        assertThat(body.has("accessToken")).isFalse();
        assertThat(body.has("refreshToken")).isFalse();
        verify(session).close(CloseStatus.NORMAL);
    }

    @Test
    void afterConnectionClosedRemovesSessionFromRegistry() throws Exception {
        UUID challengeId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID deviceId = UUID.randomUUID();
        WebSocketSession session = sessionWithAttributes(challengeId, userId, deviceId);
        when(qrChallengeService.statusOf(challengeId, userId, deviceId)).thenReturn(QrStatus.PENDING);

        handler.afterConnectionEstablished(session);
        assertThat(handler.hasSessionsFor(challengeId)).isTrue();

        handler.afterConnectionClosed(session, CloseStatus.NORMAL);
        assertThat(handler.hasSessionsFor(challengeId)).isFalse();

        handler.onQrDecision(new QrDecisionEvent(challengeId, userId, QrStatus.DENIED));
        verify(session, never()).sendMessage(any());
        verify(session, never()).close(any());
    }

    @Test
    void incomingClientMessagesAreIgnored() throws Exception {
        UUID challengeId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID deviceId = UUID.randomUUID();
        WebSocketSession session = sessionWithAttributes(challengeId, userId, deviceId);
        when(qrChallengeService.statusOf(challengeId, userId, deviceId)).thenReturn(QrStatus.PENDING);

        handler.afterConnectionEstablished(session);
        handler.handleTextMessage(session, new TextMessage("{\"status\":\"APPROVED\"}"));

        verify(session, never()).sendMessage(any());
        verify(session, never()).close(any());
        verifyNoInteractions(tokenIssuer);
    }

    private static WebSocketSession openSession(UUID challengeId, UUID userId, UUID deviceId) {
        WebSocketSession session = sessionWithAttributes(challengeId, userId, deviceId);
        when(session.isOpen()).thenReturn(true);
        return session;
    }

    private static WebSocketSession sessionWithAttributes(UUID challengeId, UUID userId, UUID deviceId) {
        WebSocketSession session = mock(WebSocketSession.class);
        Map<String, Object> attributes = new HashMap<>();
        attributes.put(QrHandshakeInterceptor.ATTR_CHALLENGE_ID, challengeId);
        attributes.put(QrHandshakeInterceptor.ATTR_USER_ID, userId);
        attributes.put(QrHandshakeInterceptor.ATTR_DEVICE_ID, deviceId);
        when(session.getAttributes()).thenReturn(attributes);
        return session;
    }

    private JsonNode captureSentJson(WebSocketSession session) throws Exception {
        ArgumentCaptor<TextMessage> captor = ArgumentCaptor.forClass(TextMessage.class);
        verify(session).sendMessage(captor.capture());
        return objectMapper.readTree(captor.getValue().getPayload());
    }
}
