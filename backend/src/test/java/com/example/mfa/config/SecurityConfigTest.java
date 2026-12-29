package com.example.mfa.config;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

class SecurityConfigTest {

    private final SecurityConfig config = new SecurityConfig();

    @Test
    void resolveBearerTokenSkipsStepRoutesIncludingEncodedPaths() {
        for (String path : new String[] {
            "/api/auth/otp/verify",
            "/api/auth/otp/%76erify",
            "/api/auth/backup-code/verify",
            "/api/auth/backup-code/%76erify",
            "/ws/qr",
            "/ws/%71r"
        }) {
            MockHttpServletRequest req = new MockHttpServletRequest("POST", path);
            req.setRequestURI(path);
            req.addHeader("Authorization", "Bearer some-step-token");
            assertNull(config.resolveBearerToken(req), "Expected null for step path " + path);
        }
    }

    @Test
    void resolveBearerTokenExtractsTokenForNonStepRoutesAndWsQrSubpaths() {
        for (String path : new String[] {"/api/me", "/api/auth/qr/approve", "/ws/qr/extra"}) {
            MockHttpServletRequest req = new MockHttpServletRequest("GET", path);
            req.setRequestURI(path);
            req.addHeader("Authorization", "Bearer access-token");
            assertEquals("access-token", config.resolveBearerToken(req), "Expected token for path " + path);
        }
    }
}
