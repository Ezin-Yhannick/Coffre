package com.example.mfa.auth;

import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService auth;
    private final SessionService sessions;

    public AuthController(AuthService auth, SessionService sessions) {
        this.auth = auth;
        this.sessions = sessions;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public StepResponse register(@Valid @RequestBody RegisterRequest req) {
        return auth.register(req);
    }

    @PostMapping("/login")
    public StepResponse login(@Valid @RequestBody LoginRequest req) {
        return auth.login(req);
    }

    /** Facteur 2. L'utilisateur est identifié par le jeton d'étape (posé par StepTokenFilter), pas par le corps. */
    @PostMapping("/otp/verify")
    public StepResponse verifyOtp(@RequestAttribute(StepTokenFilter.USER_ID_ATTRIBUTE) UUID userId,
                                  @Valid @RequestBody OtpRequest request) {
        return auth.verifyOtp(userId, request.code());
    }

    @PostMapping("/otp/resend")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resendOtp(@RequestAttribute(StepTokenFilter.USER_ID_ATTRIBUTE) UUID userId) {
        auth.resendOtp(userId);
    }

    /** Renouvelle la session : l'ancien jeton de rafraîchissement est remplacé par un nouveau. */
    @PostMapping("/refresh")
    public SessionTokens refresh(@Valid @RequestBody RefreshRequest req) {
        return sessions.refresh(req.refreshToken());
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@Valid @RequestBody RefreshRequest req) {
        sessions.logout(req.refreshToken());
    }
}