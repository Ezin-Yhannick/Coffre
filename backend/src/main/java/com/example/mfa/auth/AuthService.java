package com.example.mfa.auth;

import com.example.mfa.common.ApiException;
import com.example.mfa.user.User;
import com.example.mfa.user.UserRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import java.util.regex.Pattern;

import com.example.mfa.user.UserStatus;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    static final int MAX_FAILED_ATTEMPTS = 5;
    static final Duration LOCK_DURATION = Duration.ofMinutes(15);

    private static final Pattern PASSWORD_POLICY =
        Pattern.compile("^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[^A-Za-z0-9]).{12,128}$");

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    private final OtpService otp;
    private final String dummyHash;

    public AuthService(UserRepository users, PasswordEncoder encoder, JwtService jwt, OtpService otp) {
        this.users = users;
        this.encoder = encoder;
        this.jwt = jwt;
        this.otp = otp;
        // Sert à faire le même travail quand l'email n'existe pas (évite de révéler quels emails existent).
        this.dummyHash = encoder.encode("dummy-password-for-timing");
    }

    @Transactional
    public StepResponse register(RegisterRequest req) {
        if (!PASSWORD_POLICY.matcher(req.password()).matches()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "WEAK_PASSWORD",
                "Le mot de passe doit contenir 12 caractères minimum, avec majuscule, minuscule, chiffre et symbole.");
        }
        String email = req.email().trim().toLowerCase();
        if (users.existsByEmailIgnoreCase(email)) {
            throw new ApiException(HttpStatus.CONFLICT, "EMAIL_TAKEN", "Cette adresse email est déjà utilisée.");
        }
        User user = users.save(new User(email, req.firstName().trim(), req.lastName().trim(),
            encoder.encode(req.password())));
        otp.sendCode(user);
        return new StepResponse(jwt.issueStepToken(user.getId(), Step.OTP), Step.OTP);
    }

    @Transactional(noRollbackFor = ApiException.class)
    public StepResponse login(LoginRequest req) {
        User user = users.findByEmailIgnoreCase(req.email().trim()).orElse(null);

        if (user == null || user.getPasswordHash() == null) {
            encoder.matches(req.password(), dummyHash);
            throw invalidCredentials();
        }
        if (user.isLocked()) {
            throw new ApiException(HttpStatus.LOCKED, "ACCOUNT_LOCKED",
                "Compte temporairement verrouillé. Réessayez plus tard.");
        }
        if (!encoder.matches(req.password(), user.getPasswordHash())) {
            int attempts = user.getFailedAttempts() + 1;
            user.setFailedAttempts(attempts);
            if (attempts >= MAX_FAILED_ATTEMPTS) {
                user.setLockedUntil(Instant.now().plus(LOCK_DURATION));
                user.setFailedAttempts(0);
            }
            users.save(user);
            throw invalidCredentials();
        }

        user.setFailedAttempts(0);
        user.setLockedUntil(null);
        users.save(user);
        otp.sendCode(user);
        return new StepResponse(jwt.issueStepToken(user.getId(), Step.OTP), Step.OTP);
    }

    /** Facteur 2 : vérifie le code email. Si c'est bon, donne le jeton de l'étape QR. */
    @Transactional(noRollbackFor = ApiException.class)
    public StepResponse verifyOtp(UUID userId,String code){
        otp.verify(userId,code);
        User user = loadUser(userId);
        if (user.isLocked()){
            throw new ApiException(HttpStatus.LOCKED, "ACCOUNT_LOCKED",
                    "Compte temporairement verrouillé. Réessayez plus tard.");
        }
        if (user.getStatus() == UserStatus.PENDING){
            user.setStatus(UserStatus.ACTIVE);
            users.save(user);
        }
        return new StepResponse(jwt.issueStepToken(user.getId(), Step.QR), Step.QR);
    }

    /** Renvoie un nouveau code (au plus un toutes les 60 secondes). */
    @Transactional
    public void resendOtp(UUID userId) {
        otp.sendCode(loadUser(userId));
    }

    private User loadUser(UUID userId) {
        return users.findById(userId).orElseThrow(() ->
                new ApiException(HttpStatus.UNAUTHORIZED, "TOKEN_INVALID", "Session invalide. Recommencez la connexion."));
    }

    private ApiException invalidCredentials() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "Email ou mot de passe incorrect.");
    }
}
