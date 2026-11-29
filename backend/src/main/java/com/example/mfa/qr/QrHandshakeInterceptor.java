package com.example.mfa.qr;

import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;
import org.springframework.web.util.UriComponentsBuilder;

@Component
public class QrHandshakeInterceptor implements HandshakeInterceptor {

    static final String ATTR_CHALLENGE_ID = "challengeId";
    static final String ATTR_USER_ID = "userId";
    static final String ATTR_DEVICE_ID = "deviceId";
    private static final String CHALLENGE_ID_PARAM = "challengeId";

    private final CallerIdentityResolver callerIdentityResolver;
    private final QrChallengeService qrChallengeService;

    public QrHandshakeInterceptor(
            CallerIdentityResolver callerIdentityResolver,
            QrChallengeService qrChallengeService) {
        this.callerIdentityResolver = Objects.requireNonNull(
                callerIdentityResolver, "callerIdentityResolver must not be null");
        this.qrChallengeService = Objects.requireNonNull(
                qrChallengeService, "qrChallengeService must not be null");
    }

    @Override
    public boolean beforeHandshake(
            ServerHttpRequest request,
            ServerHttpResponse response,
            WebSocketHandler wsHandler,
            Map<String, Object> attributes) {
        if (!(request instanceof ServletServerHttpRequest servletRequest)) {
            response.setStatusCode(HttpStatus.UNAUTHORIZED);
            return false;
        }

        HttpServletRequest httpRequest = servletRequest.getServletRequest();
        CallerIdentity caller;
        try {
            caller = callerIdentityResolver.resolveStepToken(httpRequest);
        } catch (UnauthenticatedCallerException ex) {
            response.setStatusCode(HttpStatus.UNAUTHORIZED);
            return false;
        }
        if (caller == null || caller.userId() == null || caller.deviceId() == null) {
            response.setStatusCode(HttpStatus.UNAUTHORIZED);
            return false;
        }

        UUID challengeId = extractChallengeId(request, httpRequest);
        if (challengeId == null) {
            response.setStatusCode(HttpStatus.BAD_REQUEST);
            return false;
        }

        try {
            qrChallengeService.statusOf(challengeId, caller.userId(), caller.deviceId());
        } catch (InvalidQrChallengeException ex) {
            response.setStatusCode(HttpStatus.BAD_REQUEST);
            return false;
        }

        attributes.put(ATTR_CHALLENGE_ID, challengeId);
        attributes.put(ATTR_USER_ID, caller.userId());
        attributes.put(ATTR_DEVICE_ID, caller.deviceId());
        return true;
    }

    @Override
    public void afterHandshake(
            ServerHttpRequest request,
            ServerHttpResponse response,
            WebSocketHandler wsHandler,
            Exception exception) {
        // No post-handshake action required.
    }

    private static UUID extractChallengeId(ServerHttpRequest request, HttpServletRequest httpRequest) {
        String rawChallengeId = null;
        String[] paramValues = httpRequest.getParameterValues(CHALLENGE_ID_PARAM);
        if (paramValues != null) {
            if (paramValues.length != 1) {
                return null;
            }
            rawChallengeId = paramValues[0];
        } else {
            List<String> uriValues = UriComponentsBuilder.fromUri(request.getURI())
                    .build()
                    .getQueryParams()
                    .get(CHALLENGE_ID_PARAM);
            if (uriValues == null || uriValues.size() != 1) {
                return null;
            }
            rawChallengeId = uriValues.get(0);
        }

        if (rawChallengeId == null || rawChallengeId.isBlank()) {
            return null;
        }
        try {
            UUID parsed = UUID.fromString(rawChallengeId);
            return parsed.toString().equals(rawChallengeId) ? parsed : null;
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}
