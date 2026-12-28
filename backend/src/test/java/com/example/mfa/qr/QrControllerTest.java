package com.example.mfa.qr;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.mfa.common.GlobalExceptionHandler;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

@ExtendWith(MockitoExtension.class)
class QrControllerTest {

    @Mock
    private CallerIdentityResolver callerIdentityResolver;

    @Mock
    private QrChallengeService qrChallengeService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        QrController controller = new QrController(callerIdentityResolver, qrChallengeService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void challengeReturns200WithJsonUsesRemoteAddrAndCallsResolveStepTokenOnly() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID deviceId = UUID.randomUUID();
        UUID challengeId = UUID.randomUUID();
        Instant expiresAt = Instant.parse("2026-11-29T12:01:00Z");
        String payload = "v1." + challengeId + ".nonce." + expiresAt.getEpochSecond() + ".sig";

        when(callerIdentityResolver.resolveStepToken(any())).thenReturn(new CallerIdentity(userId, deviceId));
        when(qrChallengeService.create(userId, deviceId, "192.0.2.10"))
                .thenReturn(new QrChallengeResponse(challengeId, payload, expiresAt));

        mockMvc.perform(post("/api/auth/qr/challenge")
                .header("X-Forwarded-For", "203.0.113.99")
                .with(request -> {
                    request.setRemoteAddr("192.0.2.10");
                    return request;
                }))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.challengeId").value(challengeId.toString()))
                .andExpect(jsonPath("$.payload").value(payload))
                .andExpect(jsonPath("$.expiresAt").exists());

        verify(callerIdentityResolver).resolveStepToken(any());
        verify(callerIdentityResolver, never()).resolveAccessToken(any());
        verify(qrChallengeService).create(userId, deviceId, "192.0.2.10");
    }

    @Test
    void challengeWhenUnauthenticatedReturns401() throws Exception {
        when(callerIdentityResolver.resolveStepToken(any()))
                .thenThrow(new UnauthenticatedCallerException("Missing token"));

        mockMvc.perform(post("/api/auth/qr/challenge"))
                .andExpect(status().isUnauthorized());

        verify(callerIdentityResolver, never()).resolveAccessToken(any());
        verifyNoInteractions(qrChallengeService);
    }

    @Test
    void approveReturns204DelegatesWithRemoteAddrAndCallsResolveAccessTokenOnly() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID deviceId = UUID.randomUUID();
        when(callerIdentityResolver.resolveAccessToken(any())).thenReturn(new CallerIdentity(userId, deviceId));

        mockMvc.perform(post("/api/auth/qr/approve")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"payload\":\"v1.id.nonce.123.sig\",\"approve\":true}")
                .header("X-Forwarded-For", "203.0.113.99")
                .with(request -> {
                    request.setRemoteAddr("198.51.100.42");
                    return request;
                }))
                .andExpect(status().isNoContent());

        verify(callerIdentityResolver).resolveAccessToken(any());
        verify(callerIdentityResolver, never()).resolveStepToken(any());
        verify(qrChallengeService).approve(userId, deviceId, "v1.id.nonce.123.sig", true, "198.51.100.42");
    }

    @Test
    void approveWithInvalidBodyReturns400() throws Exception {
        mockMvc.perform(post("/api/auth/qr/approve")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"payload\":\"   \",\"approve\":true}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/auth/qr/approve")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"payload\":\"v1.id.nonce.123.sig\"}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(callerIdentityResolver, qrChallengeService);
    }

    @Test
    void approveWhenInvalidQrChallengeExceptionReturns400() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID deviceId = UUID.randomUUID();
        when(callerIdentityResolver.resolveAccessToken(any())).thenReturn(new CallerIdentity(userId, deviceId));
        doThrow(new InvalidQrChallengeException("Invalid or expired QR challenge"))
                .when(qrChallengeService)
                .approve(userId, deviceId, "bad-payload", true, "192.0.2.10");

        mockMvc.perform(post("/api/auth/qr/approve")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"payload\":\"bad-payload\",\"approve\":true}")
                .with(request -> {
                    request.setRemoteAddr("192.0.2.10");
                    return request;
                }))
                .andExpect(status().isBadRequest());
    }

    @Test
    void approveWhenUntrustedApproverExceptionReturns403() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID deviceId = UUID.randomUUID();
        when(callerIdentityResolver.resolveAccessToken(any())).thenReturn(new CallerIdentity(userId, deviceId));
        doThrow(new UntrustedApproverException("Approver is not trusted"))
                .when(qrChallengeService)
                .approve(userId, deviceId, "v1.id.nonce.123.sig", true, "192.0.2.10");

        mockMvc.perform(post("/api/auth/qr/approve")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"payload\":\"v1.id.nonce.123.sig\",\"approve\":true}")
                .with(request -> {
                    request.setRemoteAddr("192.0.2.10");
                    return request;
                }))
                .andExpect(status().isForbidden());
    }

    @Test
    void challengeWhenUnauthenticatedReturnsJsonCode() throws Exception {
        when(callerIdentityResolver.resolveStepToken(any()))
                .thenThrow(new UnauthenticatedCallerException("Missing token"));

        mockMvc.perform(post("/api/auth/qr/challenge"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    @Test
    void approveWhenInvalidQrChallengeReturnsJsonCode() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID deviceId = UUID.randomUUID();
        when(callerIdentityResolver.resolveAccessToken(any())).thenReturn(new CallerIdentity(userId, deviceId));
        doThrow(new InvalidQrChallengeException("Invalid or expired QR challenge"))
                .when(qrChallengeService)
                .approve(userId, deviceId, "bad-payload", true, "192.0.2.10");

        mockMvc.perform(post("/api/auth/qr/approve")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"payload\":\"bad-payload\",\"approve\":true}")
                .with(request -> {
                    request.setRemoteAddr("192.0.2.10");
                    return request;
                }))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_QR_CHALLENGE"));
    }

    @Test
    void approveWhenUntrustedApproverReturnsJsonCode() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID deviceId = UUID.randomUUID();
        when(callerIdentityResolver.resolveAccessToken(any())).thenReturn(new CallerIdentity(userId, deviceId));
        doThrow(new UntrustedApproverException("Approver is not trusted"))
                .when(qrChallengeService)
                .approve(userId, deviceId, "v1.id.nonce.123.sig", true, "192.0.2.10");

        mockMvc.perform(post("/api/auth/qr/approve")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"payload\":\"v1.id.nonce.123.sig\",\"approve\":true}")
                .with(request -> {
                    request.setRemoteAddr("192.0.2.10");
                    return request;
                }))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("UNTRUSTED_APPROVER"));
    }
}
