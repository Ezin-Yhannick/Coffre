package com.example.mfa.qr;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

@Component
public class QrWebSocketHandler extends TextWebSocketHandler {

    private static final Logger log = LoggerFactory.getLogger(QrWebSocketHandler.class);
    private static final String STATUS_APPROVED = "APPROVED";
    private static final String STATUS_DENIED = "DENIED";
    private static final String STATUS_EXPIRED = "EXPIRED";
    private static final String STATUS_ERROR = "ERROR";

    private final QrChallengeService qrChallengeService;
    private final QrTokenIssuer tokenIssuer;
    private final ObjectMapper objectMapper;
    private final ConcurrentHashMap<UUID, Set<WebSocketSession>> sessionsByChallenge = new ConcurrentHashMap<>();

    public QrWebSocketHandler(
            QrChallengeService qrChallengeService,
            QrTokenIssuer tokenIssuer,
            ObjectMapper objectMapper) {
        this.qrChallengeService = Objects.requireNonNull(qrChallengeService, "qrChallengeService must not be null");
        this.tokenIssuer = Objects.requireNonNull(tokenIssuer, "tokenIssuer must not be null");
        this.objectMapper = Objects.requireNonNull(objectMapper, "objectMapper must not be null");
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        UUID challengeId = getUuidAttribute(session, QrHandshakeInterceptor.ATTR_CHALLENGE_ID);
        UUID userId = getUuidAttribute(session, QrHandshakeInterceptor.ATTR_USER_ID);
        UUID deviceId = getUuidAttribute(session, QrHandshakeInterceptor.ATTR_DEVICE_ID);
        if (challengeId == null || userId == null || deviceId == null) {
            sendAndClose(session, new QrWsMessage(STATUS_ERROR, null, null));
            return;
        }

        sessionsByChallenge
                .computeIfAbsent(challengeId, ignored -> ConcurrentHashMap.newKeySet())
                .add(session);

        QrStatus currentStatus;
        try {
            currentStatus = qrChallengeService.statusOf(challengeId, userId, deviceId);
        } catch (InvalidQrChallengeException ex) {
            sendAndClose(session, new QrWsMessage(STATUS_ERROR, null, null));
            return;
        }
        handleStatusForSession(session, challengeId, userId, deviceId, currentStatus);
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) {
        // Client messages are intentionally ignored.
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        removeSession(session);
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onQrDecision(QrDecisionEvent event) {
        if (event == null || event.challengeId() == null || event.status() == null) {
            return;
        }
        Set<WebSocketSession> sessions = sessionsByChallenge.get(event.challengeId());
        if (sessions == null || sessions.isEmpty()) {
            return;
        }
        for (WebSocketSession session : List.copyOf(sessions)) {
            UUID userId = getUuidAttribute(session, QrHandshakeInterceptor.ATTR_USER_ID);
            UUID deviceId = getUuidAttribute(session, QrHandshakeInterceptor.ATTR_DEVICE_ID);
            if (userId == null || deviceId == null) {
                sendAndClose(session, new QrWsMessage(STATUS_ERROR, null, null));
                continue;
            }
            handleStatusForSession(session, event.challengeId(), userId, deviceId, event.status());
        }
    }

    @Scheduled(fixedDelay = 5000)
    public void sweepExpired() {
        for (UUID challengeId : List.copyOf(sessionsByChallenge.keySet())) {
            Set<WebSocketSession> sessions = sessionsByChallenge.get(challengeId);
            if (sessions == null || sessions.isEmpty()) {
                continue;
            }
            List<WebSocketSession> snapshot = List.copyOf(sessions);
            WebSocketSession firstSession = snapshot.get(0);
            UUID userId = getUuidAttribute(firstSession, QrHandshakeInterceptor.ATTR_USER_ID);
            UUID deviceId = getUuidAttribute(firstSession, QrHandshakeInterceptor.ATTR_DEVICE_ID);
            if (userId == null || deviceId == null) {
                for (WebSocketSession session : snapshot) {
                    sendAndClose(session, new QrWsMessage(STATUS_ERROR, null, null));
                }
                continue;
            }
            QrStatus status;
            try {
                status = qrChallengeService.statusOf(challengeId, userId, deviceId);
            } catch (InvalidQrChallengeException ex) {
                for (WebSocketSession session : snapshot) {
                    sendAndClose(session, new QrWsMessage(STATUS_ERROR, null, null));
                }
                continue;
            }
            if (status == QrStatus.EXPIRED) {
                for (WebSocketSession session : snapshot) {
                    sendAndClose(session, new QrWsMessage(STATUS_EXPIRED, null, null));
                }
            }
        }
    }

    boolean hasSessionsFor(UUID challengeId) {
        Set<WebSocketSession> sessions = sessionsByChallenge.get(challengeId);
        return sessions != null && !sessions.isEmpty();
    }

    private void handleStatusForSession(
            WebSocketSession session,
            UUID challengeId,
            UUID userId,
            UUID deviceId,
            QrStatus status) {
        switch (status) {
            case PENDING -> {
                // Keep session open while awaiting decision or expiration.
            }
            case DENIED -> sendAndClose(session, new QrWsMessage(STATUS_DENIED, null, null));
            case EXPIRED -> sendAndClose(session, new QrWsMessage(STATUS_EXPIRED, null, null));
            case USED -> sendAndClose(session, new QrWsMessage(STATUS_ERROR, null, null));
            case APPROVED -> {
                boolean consumed = qrChallengeService.consumeApproved(challengeId, userId, deviceId);
                if (!consumed) {
                    sendAndClose(session, new QrWsMessage(STATUS_ERROR, null, null));
                    return;
                }
                try {
                    TokenPair tokens = tokenIssuer.issueFor(userId, deviceId);
                    if (tokens == null || tokens.accessToken() == null || tokens.refreshToken() == null) {
                        log.warn("Token issuer returned incomplete token pair for challenge {}", challengeId);
                        sendAndClose(session, new QrWsMessage(STATUS_ERROR, null, null));
                        return;
                    }
                    sendAndClose(
                            session,
                            new QrWsMessage(STATUS_APPROVED, tokens.accessToken(), tokens.refreshToken()));
                } catch (RuntimeException ex) {
                    log.warn("Token issuance failed for challenge {}", challengeId);
                    sendAndClose(session, new QrWsMessage(STATUS_ERROR, null, null));
                }
            }
        }
    }

    private void sendAndClose(WebSocketSession session, QrWsMessage message) {
        String payload;
        try {
            payload = objectMapper.writeValueAsString(message);
        } catch (JsonProcessingException ex) {
            log.warn("Failed to serialize QR WebSocket message");
            synchronized (session) {
                closeQuietly(session, CloseStatus.SERVER_ERROR);
            }
            return;
        }
        synchronized (session) {
            if (!session.isOpen()) {
                return;
            }
            try {
                session.sendMessage(new TextMessage(payload));
            } catch (IOException ex) {
                log.debug("Failed to send QR WebSocket message");
            } finally {
                closeQuietly(session, CloseStatus.NORMAL);
            }
        }
    }

    private void removeSession(WebSocketSession session) {
        UUID challengeId = getUuidAttribute(session, QrHandshakeInterceptor.ATTR_CHALLENGE_ID);
        if (challengeId != null) {
            sessionsByChallenge.computeIfPresent(challengeId, (id, sessions) -> {
                sessions.remove(session);
                return sessions.isEmpty() ? null : sessions;
            });
        }
    }

    private static void closeQuietly(WebSocketSession session, CloseStatus status) {
        if (!session.isOpen()) {
            return;
        }
        try {
            session.close(status);
        } catch (IOException ex) {
            log.debug("Failed to close QR WebSocket session");
        }
    }

    private static UUID getUuidAttribute(WebSocketSession session, String key) {
        Object value = session.getAttributes().get(key);
        return value instanceof UUID uuid ? uuid : null;
    }
}
