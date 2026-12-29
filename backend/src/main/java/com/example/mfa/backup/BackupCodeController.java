package com.example.mfa.backup;

import com.example.mfa.common.ApiException;
import com.example.mfa.device.DeviceService;
import com.example.mfa.qr.CallerIdentity;
import com.example.mfa.qr.CallerIdentityResolver;
import com.example.mfa.qr.QrTokenIssuer;
import com.example.mfa.qr.TokenPair;
import com.example.mfa.user.User;
import com.example.mfa.user.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.util.List;
import java.util.Objects;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class BackupCodeController {

    private final CallerIdentityResolver callerIdentityResolver;
    private final BackupCodeService backupCodeService;
    private final QrTokenIssuer tokenIssuer;
    private final DeviceService deviceService;
    private final UserRepository userRepository;

    public BackupCodeController(
            CallerIdentityResolver callerIdentityResolver,
            BackupCodeService backupCodeService,
            QrTokenIssuer tokenIssuer,
            DeviceService deviceService,
            UserRepository userRepository) {
        this.callerIdentityResolver = Objects.requireNonNull(
                callerIdentityResolver, "callerIdentityResolver must not be null");
        this.backupCodeService = Objects.requireNonNull(
                backupCodeService, "backupCodeService must not be null");
        this.tokenIssuer = Objects.requireNonNull(
                tokenIssuer, "tokenIssuer must not be null");
        this.deviceService = Objects.requireNonNull(
                deviceService, "deviceService must not be null");
        this.userRepository = Objects.requireNonNull(
                userRepository, "userRepository must not be null");
    }

    @PostMapping("/api/auth/backup-code/verify")
    public ResponseEntity<VerifyResponse> verify(
            @Valid @RequestBody VerifyRequest body,
            HttpServletRequest request) {
        CallerIdentity caller = callerIdentityResolver.resolveStepToken(request);
        User user = userRepository.findById(caller.userId())
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "TOKEN_INVALID",
                        "Session invalide. Recommencez la connexion."));
        if (user.isLocked()) {
            throw new ApiException(HttpStatus.LOCKED, "ACCOUNT_LOCKED",
                    "Compte temporairement verrouillé. Réessayez plus tard.");
        }
        boolean ownedByUser = caller.deviceId() != null
                && deviceService.listForUser(caller.userId()).stream()
                        .anyMatch(d -> caller.deviceId().equals(d.getId()));
        if (!ownedByUser) {
            throw new InvalidBackupCodeException();
        }
        if (!backupCodeService.consume(
                caller.userId(), caller.deviceId(), body.code(), request.getRemoteAddr())) {
            throw new InvalidBackupCodeException();
        }
        TokenPair tokens = tokenIssuer.issueFor(caller.userId(), caller.deviceId());
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(new VerifyResponse(tokens.accessToken(), tokens.refreshToken()));
    }

    @GetMapping("/api/me/backup-codes")
    public RemainingResponse remaining(HttpServletRequest request) {
        CallerIdentity caller = callerIdentityResolver.resolveAccessToken(request);
        return new RemainingResponse(backupCodeService.remaining(caller.userId()));
    }

    @PostMapping("/api/me/backup-codes/regenerate")
    public ResponseEntity<CodesResponse> regenerate(HttpServletRequest request) {
        CallerIdentity caller = callerIdentityResolver.resolveAccessToken(request);
        if (caller.deviceId() == null || !deviceService.isTrusted(caller.userId(), caller.deviceId())) {
            throw new UntrustedDeviceException();
        }
        List<String> codes = backupCodeService.generateForUser(
                caller.userId(), caller.deviceId(), request.getRemoteAddr());
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(new CodesResponse(codes));
    }

    public record VerifyRequest(@NotBlank String code) {
    }

    public record VerifyResponse(String accessToken, String refreshToken) {
    }

    public record RemainingResponse(long remaining) {
    }

    public record CodesResponse(List<String> codes) {
    }
}
