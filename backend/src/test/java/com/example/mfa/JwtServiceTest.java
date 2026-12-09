package com.example.mfa;

import static org.junit.jupiter.api.Assertions.*;

import com.example.mfa.auth.JwtService;
import com.example.mfa.auth.Step;
import com.example.mfa.user.Role;
import io.jsonwebtoken.JwtException;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class JwtServiceTest {

    private final JwtService jwt = new JwtService("test-secret-test-secret-test-secret-123", 15);

    @Test
    void stepTokenCarriesUserAndStep() {
        UUID id = UUID.randomUUID();
        var claims = jwt.parse(jwt.issueStepToken(id, Step.QR));
        assertEquals(id.toString(), claims.getSubject());
        assertEquals("QR", claims.get("step", String.class));
        assertEquals("step", claims.get("typ", String.class));
    }

    @Test
    void tamperedTokenIsRejected() {
        String token = jwt.issueStepToken(UUID.randomUUID(), Step.OTP);
        assertThrows(JwtException.class, () -> jwt.parse(token.substring(0, token.length() - 3) + "abc"));
    }

    @Test
    void accessTokenCarriesRoleAndIsNotAStepToken() {
        UUID id = UUID.randomUUID();
        var claims = jwt.parse(jwt.issueAccessToken(id, Role.ADMIN));
        assertEquals(id.toString(), claims.getSubject());
        assertEquals("access", claims.get("typ", String.class));
        assertEquals("ADMIN", claims.get("role", String.class));
        assertNull(claims.get("step"));
    }

    @Test
    void accessTokenExpiresAfterConfiguredMinutes() {
        var claims = jwt.parse(jwt.issueAccessToken(UUID.randomUUID(), Role.USER));
        long seconds = (claims.getExpiration().getTime() - claims.getIssuedAt().getTime()) / 1000;
        assertEquals(15 * 60, seconds);
    }
}
