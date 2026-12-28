package com.example.mfa.qr;

import static org.junit.jupiter.api.Assertions.*;

import com.example.mfa.auth.JwtService;
import com.example.mfa.auth.StepTokenFilter;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

class JwtCallerIdentityResolverTest {

    private final JwtCallerIdentityResolver resolver = new JwtCallerIdentityResolver();

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void resolveStepTokenReturnsCallerIdentityWhenAttributesPresent() {
        UUID userId = UUID.randomUUID();
        UUID deviceId = UUID.randomUUID();
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setAttribute(StepTokenFilter.USER_ID_ATTRIBUTE, userId);
        request.setAttribute(StepTokenFilter.DEVICE_ID_ATTRIBUTE, deviceId);

        CallerIdentity identity = resolver.resolveStepToken(request);

        assertEquals(userId, identity.userId());
        assertEquals(deviceId, identity.deviceId());
    }

    @Test
    void resolveStepTokenThrowsWhenAttributesMissingOrInvalidType() {
        MockHttpServletRequest missingDevice = new MockHttpServletRequest();
        missingDevice.setAttribute(StepTokenFilter.USER_ID_ATTRIBUTE, UUID.randomUUID());
        assertThrows(UnauthenticatedCallerException.class, () -> resolver.resolveStepToken(missingDevice));

        MockHttpServletRequest missingUser = new MockHttpServletRequest();
        missingUser.setAttribute(StepTokenFilter.DEVICE_ID_ATTRIBUTE, UUID.randomUUID());
        assertThrows(UnauthenticatedCallerException.class, () -> resolver.resolveStepToken(missingUser));

        MockHttpServletRequest wrongType = new MockHttpServletRequest();
        wrongType.setAttribute(StepTokenFilter.USER_ID_ATTRIBUTE, UUID.randomUUID().toString());
        wrongType.setAttribute(StepTokenFilter.DEVICE_ID_ATTRIBUTE, UUID.randomUUID());
        assertThrows(UnauthenticatedCallerException.class, () -> resolver.resolveStepToken(wrongType));
    }

    @Test
    void resolveAccessTokenReturnsCallerIdentityForValidJwtAuthenticationToken() {
        UUID userId = UUID.randomUUID();
        UUID deviceId = UUID.randomUUID();
        Jwt jwt = Jwt.withTokenValue("token")
                .header("alg", "HS256")
                .subject(userId.toString())
                .claim(JwtService.DEVICE_CLAIM, deviceId.toString())
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(60))
                .build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt, List.of()));

        CallerIdentity identity = resolver.resolveAccessToken(new MockHttpServletRequest());

        assertEquals(userId, identity.userId());
        assertEquals(deviceId, identity.deviceId());
    }

    @Test
    void resolveAccessTokenThrowsWhenDidMissing() {
        Jwt jwt = Jwt.withTokenValue("token")
                .header("alg", "HS256")
                .subject(UUID.randomUUID().toString())
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(60))
                .build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt, List.of()));

        assertThrows(
                UnauthenticatedCallerException.class,
                () -> resolver.resolveAccessToken(new MockHttpServletRequest()));
    }

    @Test
    void resolveAccessTokenThrowsWhenSubInvalid() {
        Jwt jwt = Jwt.withTokenValue("token")
                .header("alg", "HS256")
                .subject("not-a-uuid")
                .claim(JwtService.DEVICE_CLAIM, UUID.randomUUID().toString())
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(60))
                .build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt, List.of()));

        assertThrows(
                UnauthenticatedCallerException.class,
                () -> resolver.resolveAccessToken(new MockHttpServletRequest()));
    }

    @Test
    void resolveAccessTokenThrowsWhenNoOrUnauthenticatedAuthentication() {
        assertThrows(
                UnauthenticatedCallerException.class,
                () -> resolver.resolveAccessToken(new MockHttpServletRequest()));

        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("user", "pass", List.of()));
        assertThrows(
                UnauthenticatedCallerException.class,
                () -> resolver.resolveAccessToken(new MockHttpServletRequest()));

        Jwt jwt = Jwt.withTokenValue("token")
                .header("alg", "HS256")
                .subject(UUID.randomUUID().toString())
                .claim(JwtService.DEVICE_CLAIM, UUID.randomUUID().toString())
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(60))
                .build();
        JwtAuthenticationToken unauthenticated = new JwtAuthenticationToken(jwt);
        unauthenticated.setAuthenticated(false);
        SecurityContextHolder.getContext().setAuthentication(unauthenticated);
        assertThrows(
                UnauthenticatedCallerException.class,
                () -> resolver.resolveAccessToken(new MockHttpServletRequest()));
    }
}
