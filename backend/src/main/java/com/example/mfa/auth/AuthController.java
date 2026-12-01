package com.example.mfa.auth;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService auth;

    public AuthController(AuthService auth) {
        this.auth = auth;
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
                                    @Valid @RequestBody OtpRequest request){
        return verifyOtp(userId, request);
    }

    @PostMapping("/otp/resend")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resendOtp(@RequestAttribute(StepTokenFilter.USER_ID_ATTRIBUTE) UUID userId){
        auth.resendOtp(userId);
    }
}
