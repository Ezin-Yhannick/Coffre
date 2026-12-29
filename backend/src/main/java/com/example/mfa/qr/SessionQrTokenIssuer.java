package com.example.mfa.qr;

import com.example.mfa.auth.SessionService;
import com.example.mfa.auth.SessionTokens;
import com.example.mfa.common.ApiException;
import com.example.mfa.user.User;
import com.example.mfa.user.UserRepository;
import java.util.Objects;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Component
public class SessionQrTokenIssuer implements QrTokenIssuer {

    private final UserRepository userRepository;
    private final SessionService sessionService;

    public SessionQrTokenIssuer(UserRepository userRepository, SessionService sessionService) {
        this.userRepository = Objects.requireNonNull(userRepository, "userRepository must not be null");
        this.sessionService = Objects.requireNonNull(sessionService, "sessionService must not be null");
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public TokenPair issueFor(UUID userId, UUID deviceId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalStateException("User not found"));
        if (user.isLocked()) {
            throw new ApiException(HttpStatus.LOCKED, "ACCOUNT_LOCKED",
                    "Compte temporairement verrouillé. Réessayez plus tard.");
        }
        SessionTokens tokens = sessionService.create(user, deviceId);
        return new TokenPair(tokens.accessToken(), tokens.refreshToken());
    }
}
