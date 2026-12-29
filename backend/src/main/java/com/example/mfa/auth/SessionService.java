package com.example.mfa.auth;

import com.example.mfa.common.ApiException;
import com.example.mfa.user.User;
import com.example.mfa.user.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

@Service
public class SessionService {

    private final SecureRandom random = new SecureRandom();

    private final RefreshTokenRepository tokens;
    private final UserRepository users;
    private final JwtService jwt;
    private final long refreshDays;

    public SessionService(RefreshTokenRepository tokens, UserRepository users, JwtService jwt,
                          @Value("${app.jwt.refresh-days}") long refreshDays){
        this.tokens = tokens;
        this.users = users;
        this.jwt = jwt;
        this.refreshDays = refreshDays;
    }

    /** Ouvre une session : un jeton d'accès court et un jeton de rafraîchissement stocké haché. */
    @Transactional
    public SessionTokens create(User user){
        return create(user, null);
    }

    /** Ouvre une session liée à un appareil : un jeton d'accès court et un jeton de rafraîchissement stocké haché. */
    @Transactional
    public SessionTokens create(User user, UUID deviceId){
        return new SessionTokens(
                jwt.issueAccessToken(user.getId(), deviceId, user.getRole()),
                newRefreshToken(user.getId(), deviceId));
    }

    @Transactional(noRollbackFor = ApiException.class)
    public SessionTokens refresh(String refreshToken){
        RefreshToken stored = tokens.findByTokenHash(hash(refreshToken)).orElseThrow(this::invalid);

        if (stored.isRevoked()){
            tokens.revokeAllByUserId(stored.getUserId());
            throw new ApiException(HttpStatus.UNAUTHORIZED, "REFRESH_REUSED",
                    "Session invalide. Reconnectez-vous.");
        }

        if (stored.isExpired()){
            throw invalid();
        }

        User user = users.findById(stored.getUserId()).orElseThrow(this::invalid);

        if (user.isLocked()){
            throw new ApiException(HttpStatus.LOCKED, "ACCOUNT_LOCKED", "Compte temporairement verrouillé.");
        }

        stored.revoke();
        tokens.save(stored);
        return create(user, stored.getDeviceId());
    }

    /** Ferme la session de ce jeton. Sans effet (et sans erreur) si le jeton est inconnu. */
    @Transactional
    public void logout(String refreshToken) {
        tokens.findByTokenHash(hash(refreshToken)).ifPresent(t -> {
            t.revoke();
            tokens.save(t);
        });
    }

    /** Ferme toutes les sessions de l'utilisateur (déconnexion partout, changement de mot de passe). */
    @Transactional
    public void logoutAll(UUID userId) {
        tokens.revokeAllByUserId(userId);
    }


    private String newRefreshToken(UUID userId, UUID deviceId) {
        byte[] bytes = new byte[32]; // 256 bits aléatoires
        random.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        tokens.save(new RefreshToken(userId, deviceId, hash(token), Instant.now().plus(Duration.ofDays(refreshDays))));
        return token;
    }

    private static String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e); // SHA-256 existe toujours en Java
        }
    }

    private ApiException invalid() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "REFRESH_INVALID", "Session expirée. Reconnectez-vous.");
    }
}
