package com.example.mfa;

import static org.junit.jupiter.api.Assertions.*;

import com.example.mfa.auth.JwtService;
import com.example.mfa.auth.Step;
import com.example.mfa.user.Role;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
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

    @Test
    void stepTokenWithDeviceIdCarriesDidClaimAndOldOverloadOmitsIt() {
        UUID userId = UUID.randomUUID();
        UUID deviceId = UUID.randomUUID();

        var withDevice = jwt.parse(jwt.issueStepToken(userId, deviceId, Step.QR));
        assertEquals(deviceId.toString(), withDevice.get(JwtService.DEVICE_CLAIM, String.class));
        assertEquals(deviceId, JwtService.deviceIdOf(withDevice));

        var withoutDevice = jwt.parse(jwt.issueStepToken(userId, Step.QR));
        assertNull(withoutDevice.get(JwtService.DEVICE_CLAIM));
        assertNull(JwtService.deviceIdOf(withoutDevice));
    }

    @Test
    void accessTokenWithDeviceIdCarriesDidClaimAndOldOverloadOmitsIt() {
        UUID userId = UUID.randomUUID();
        UUID deviceId = UUID.randomUUID();

        var withDevice = jwt.parse(jwt.issueAccessToken(userId, deviceId, Role.USER));
        assertEquals(deviceId.toString(), withDevice.get(JwtService.DEVICE_CLAIM, String.class));
        assertEquals(deviceId, JwtService.deviceIdOf(withDevice));

        var withoutDevice = jwt.parse(jwt.issueAccessToken(userId, Role.USER));
        assertNull(withoutDevice.get(JwtService.DEVICE_CLAIM));
        assertNull(JwtService.deviceIdOf(withoutDevice));
    }

    @Test
    void deviceIdOfIsRobustAgainstMissingInvalidAndNonStringClaims() {
        UUID deviceId = UUID.randomUUID();
        assertNull(JwtService.deviceIdOf(null));
        assertNull(JwtService.deviceIdOf(Jwts.claims().build()));
        assertNull(JwtService.deviceIdOf(Jwts.claims().add(JwtService.DEVICE_CLAIM, "not-a-uuid").build()));
        assertNull(JwtService.deviceIdOf(Jwts.claims().add(JwtService.DEVICE_CLAIM, 12345).build()));
        assertEquals(deviceId, JwtService.deviceIdOf(
                Jwts.claims().add(JwtService.DEVICE_CLAIM, deviceId.toString()).build()));
    }
}
