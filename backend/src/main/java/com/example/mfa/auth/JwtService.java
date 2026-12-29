package com.example.mfa.auth;

import com.example.mfa.user.Role;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.Map;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class JwtService {

    public static final String DEVICE_CLAIM = "did";
    private static final long STEP_TOKEN_SECONDS = 600; // 10 min pour finir une étape

    private final SecretKey key;
    private final long accessMinutes;

    public JwtService(@Value("${app.jwt.secret}") String secret,
                      @Value("${app.jwt.access-minutes}") long accessMinutes) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8)); // 32 octets minimum
        this.accessMinutes = accessMinutes;
    }

    /** Jeton limité : ne donne accès qu'à l'étape suivante, jamais à l'API protégée. */
    public String issueStepToken(UUID userId, Step step) {
        return issueStepToken(userId, null, step);
    }

    /** Jeton limité lié à un appareil : ne donne accès qu'à l'étape suivante, jamais à l'API protégée. */
    public String issueStepToken(UUID userId, UUID deviceId, Step step) {
        Instant now = Instant.now();
        var builder = Jwts.builder()
                .subject(userId.toString())
                .claim("typ", "step")
                .claim("step", step.name())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(STEP_TOKEN_SECONDS)));
        if (deviceId != null) {
            builder.claim(DEVICE_CLAIM, deviceId.toString());
        }
        return builder.signWith(key).compact();
    }

    /** Jeton d'accès : à présenter à chaque appel de l'API protégée, valable quelques minutes seulement. */
    public String issueAccessToken(UUID userId, Role role) {
        return issueAccessToken(userId, null, role);
    }

    /** Jeton d'accès lié à un appareil : à présenter à chaque appel de l'API protégée, valable quelques minutes seulement. */
    public String issueAccessToken(UUID userId, UUID deviceId, Role role) {
        Instant now = Instant.now();
        var builder = Jwts.builder()
                .subject(userId.toString())
                .claim("typ", "access")
                .claim("role", role.name())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(accessMinutes * 60)));
        if (deviceId != null) {
            builder.claim(DEVICE_CLAIM, deviceId.toString());
        }
        return builder.signWith(key).compact();
    }

    /** Extrait l'identifiant d'appareil ("did") ou renvoie null s'il est absent ou invalide. */
    public static UUID deviceIdOf(Map<String, ?> claims) {
        if (claims == null) {
            return null;
        }
        Object raw = claims.get(DEVICE_CLAIM);
        if (!(raw instanceof String value) || value.isBlank()) {
            return null;
        }
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** Lève JwtException si la signature ou la date est invalide. */
    public Claims parse(String token) {
        return Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
    }
}