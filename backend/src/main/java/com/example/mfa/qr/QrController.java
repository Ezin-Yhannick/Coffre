package com.example.mfa.qr;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.Objects;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth/qr")
public class QrController {

    private final CallerIdentityResolver callerIdentityResolver;
    private final QrChallengeService qrChallengeService;

    public QrController(
            CallerIdentityResolver callerIdentityResolver,
            QrChallengeService qrChallengeService) {
        this.callerIdentityResolver = Objects.requireNonNull(
                callerIdentityResolver, "callerIdentityResolver must not be null");
        this.qrChallengeService = Objects.requireNonNull(
                qrChallengeService, "qrChallengeService must not be null");
    }

    @PostMapping("/challenge")
    public QrChallengeResponse challenge(HttpServletRequest request) {
        CallerIdentity caller = callerIdentityResolver.resolveStepToken(request);
        return qrChallengeService.create(caller.userId(), caller.deviceId(), request.getRemoteAddr());
    }

    @PostMapping("/approve")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void approve(@Valid @RequestBody ApproveRequest body, HttpServletRequest request) {
        CallerIdentity caller = callerIdentityResolver.resolveAccessToken(request);
        qrChallengeService.approve(
                caller.userId(),
                caller.deviceId(),
                body.payload(),
                body.approve(),
                request.getRemoteAddr());
    }

    public record ApproveRequest(@NotBlank String payload, @NotNull Boolean approve) {
    }
}
