package com.example.mfa.qr;

import com.example.mfa.auth.JwtService;
import com.example.mfa.auth.StepTokenFilter;
import jakarta.servlet.http.HttpServletRequest;
import java.util.UUID;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

@Component
public class JwtCallerIdentityResolver implements CallerIdentityResolver {

    @Override
    public CallerIdentity resolveStepToken(HttpServletRequest request) {
        if (request == null) {
            throw new UnauthenticatedCallerException("Missing step token identity");
        }
        Object rawUserId = request.getAttribute(StepTokenFilter.USER_ID_ATTRIBUTE);
        Object rawDeviceId = request.getAttribute(StepTokenFilter.DEVICE_ID_ATTRIBUTE);
        if (!(rawUserId instanceof UUID userId) || !(rawDeviceId instanceof UUID deviceId)) {
            throw new UnauthenticatedCallerException("Missing or invalid step token identity");
        }
        return new CallerIdentity(userId, deviceId);
    }

    @Override
    public CallerIdentity resolveAccessToken(HttpServletRequest request) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (!(authentication instanceof JwtAuthenticationToken jwtAuth) || !jwtAuth.isAuthenticated()) {
            throw new UnauthenticatedCallerException("Missing or invalid access token");
        }
        Jwt jwt = jwtAuth.getToken();
        if (jwt == null) {
            throw new UnauthenticatedCallerException("Missing or invalid access token");
        }
        UUID userId = parseUuid(jwt.getSubject());
        UUID deviceId = parseUuid(jwt.getClaim(JwtService.DEVICE_CLAIM));
        if (userId == null || deviceId == null) {
            throw new UnauthenticatedCallerException("Missing or invalid access token claims");
        }
        return new CallerIdentity(userId, deviceId);
    }

    private static UUID parseUuid(Object raw) {
        if (!(raw instanceof String value) || value.isBlank()) {
            return null;
        }
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
