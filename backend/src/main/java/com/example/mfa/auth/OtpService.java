package com.example.mfa.auth;

import com.example.mfa.common.ApiException;
import com.example.mfa.mail.MailService;
import com.example.mfa.user.User;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OtpService {

    private final SecureRandom random = new SecureRandom();

    private final OtpRepository otps;
    private final PasswordEncoder encoder;
    private final MailService mail;
    private final int ttlMinutes;
    private final int maxAttempts;
    private final int resendSeconds;

    public OtpService(OtpRepository otps, PasswordEncoder encoder, MailService mail,
                      @Value("${app.otp.ttl-minutes}") int ttlMinutes,
                      @Value("${app.otp.max-attempts}") int maxAttempts,
                      @Value("${app.otp.resend-seconds}") int resendSeconds) {
        this.otps = otps;
        this.encoder = encoder;
        this.mail = mail;
        this.ttlMinutes = ttlMinutes;
        this.maxAttempts = maxAttempts;
        this.resendSeconds = resendSeconds;
    }

    /** Génère un nouveau code, l'enregistre (haché) et l'envoie par email. */
    @Transactional(noRollbackFor = ApiException.class)
    public void sendCode(User user) {
        otps.findFirstByUserIdOrderByCreatedAtDesc(user.getId()).ifPresent(last -> {
            if (last.getCreatedAt().plus(Duration.ofSeconds(resendSeconds)).isAfter(Instant.now())) {
                throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "OTP_RESEND_TOO_SOON",
                        "Veuillez attendre " + resendSeconds + " secondes avant de demander un nouveau code.");
            }
        });

        String code = String.format("%06d", random.nextInt(1_000_000));
        otps.save(new OtpCode(user.getId(), encoder.encode(code), Instant.now().plus(Duration.ofMinutes(ttlMinutes))));
        mail.sendOtp(user.getEmail(), code, ttlMinutes);
    }

    /** Vérifie le code saisi. Lève une ApiException s'il est faux, expiré, déjà utilisé ou trop essayé. */
    @Transactional(noRollbackFor = ApiException.class) // le compteur d'essais doit être conservé après un échec
    public void verify(UUID userId, String code) {
        OtpCode otp = otps.findFirstByUserIdOrderByCreatedAtDesc(userId).orElseThrow(this::invalid);

        if (otp.isUsed() || otp.isExpired()) {
            throw invalid();
        }
        if (otp.getAttempts() >= maxAttempts) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "OTP_TOO_MANY_ATTEMPTS",
                    "Trop d'essais. Demandez un nouveau code.");
        }
        if (!encoder.matches(code, otp.getCodeHash())) {
            otp.incrementAttempts();
            otps.save(otp);
            throw invalid();
        }
        otp.markUsed();
        otps.save(otp);
    }

    private ApiException invalid() {
        return new ApiException(HttpStatus.BAD_REQUEST, "OTP_INVALID", "Code incorrect ou expiré.");
    }
}