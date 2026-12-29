package com.example.mfa.auth;

import com.example.mfa.audit.AuditEvent;
import com.example.mfa.audit.AuditService;
import com.example.mfa.backup.BackupCodeService;
import com.example.mfa.common.ApiException;
import com.example.mfa.device.Device;
import com.example.mfa.device.DeviceService;
import com.example.mfa.user.User;
import com.example.mfa.user.UserRepository;
import com.example.mfa.user.UserStatus;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;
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
    private final DeviceService deviceService;
    private final SessionService sessions;
    private final BackupCodeService backupCodeService;
    private final AuditService auditService;
    private final String dummyHash;

    public AuthService(
            UserRepository users,
            PasswordEncoder encoder,
            JwtService jwt,
            OtpService otp,
            DeviceService deviceService,
            SessionService sessions,
            BackupCodeService backupCodeService,
            AuditService auditService) {
        this.users = users;
        this.encoder = encoder;
        this.jwt = jwt;
        this.otp = otp;
        this.deviceService = deviceService;
        this.sessions = sessions;
        this.backupCodeService = backupCodeService;
        this.auditService = auditService;
        // Sert à faire le même travail quand l'email n'existe pas (évite de révéler quels emails existent).
        this.dummyHash = encoder.encode("dummy-password-for-timing");
    }

    @Transactional
    public StepResponse register(RegisterRequest req, String ip) {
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
        UUID deviceId = resolveDevice(user.getId(), req.device(), req.deviceId(), ip);
        return new StepResponse(jwt.issueStepToken(user.getId(), deviceId, Step.OTP), Step.OTP, deviceId);
    }

    @Transactional(noRollbackFor = ApiException.class)
    public StepResponse login(LoginRequest req, String ip) {
        User user = users.findByEmailIgnoreCase(req.email().trim()).orElse(null);

        if (user == null || user.getPasswordHash() == null) {
            encoder.matches(req.password(), dummyHash);
            UUID userId = user == null ? null : user.getId();
            UUID knownDeviceId = userId == null ? null : ownedDeviceId(userId, req.deviceId());
            auditService.log(userId, knownDeviceId, AuditEvent.LOGIN_FAIL, ip, null);
            throw invalidCredentials();
        }
        if (user.isLocked()) {
            auditService.log(user.getId(), ownedDeviceId(user.getId(), req.deviceId()),
                    AuditEvent.LOGIN_FAIL, ip, null);
            throw accountLocked();
        }
        if (!encoder.matches(req.password(), user.getPasswordHash())) {
            int attempts = user.getFailedAttempts() + 1;
            user.setFailedAttempts(attempts);
            if (attempts >= MAX_FAILED_ATTEMPTS) {
                user.setLockedUntil(Instant.now().plus(LOCK_DURATION));
                user.setFailedAttempts(0);
            }
            users.save(user);
            auditService.log(user.getId(), ownedDeviceId(user.getId(), req.deviceId()),
                    AuditEvent.LOGIN_FAIL, ip, null);
            throw invalidCredentials();
        }

        user.setFailedAttempts(0);
        user.setLockedUntil(null);
        users.save(user);
        otp.sendCode(user);

        UUID deviceId = resolveDevice(user.getId(), req.device(), req.deviceId(), ip);
        auditService.log(user.getId(), deviceId, AuditEvent.LOGIN_OK, ip, null);
        return new StepResponse(jwt.issueStepToken(user.getId(), deviceId, Step.OTP), Step.OTP, deviceId);
    }

    /** Facteur 2 : vérifie le code email. Donne une session à l'inscription, sinon le jeton de l'étape QR. */
    @Transactional(noRollbackFor = ApiException.class)
    public StepResponse verifyOtp(UUID userId, UUID deviceId, String code, String ip) {
        if (deviceId == null) {
            auditService.log(userId, null, AuditEvent.OTP_FAIL, ip, null);
            throw tokenInvalid();
        }
        List<Device> userDevices = deviceService.listForUser(userId);
        boolean ownedByUser = userDevices.stream().anyMatch(d -> deviceId.equals(d.getId()));
        if (!ownedByUser) {
            auditService.log(userId, null, AuditEvent.OTP_FAIL, ip, null);
            throw tokenInvalid();
        }

        try {
            otp.verify(userId, code);
        } catch (ApiException ex) {
            auditService.log(userId, deviceId, AuditEvent.OTP_FAIL, ip, null);
            throw ex;
        }

        User user = loadUser(userId);
        if (user.isLocked()) {
            auditService.log(userId, deviceId, AuditEvent.OTP_FAIL, ip, null);
            throw accountLocked();
        }

        boolean wasPending = user.getStatus() == UserStatus.PENDING;
        if (wasPending) {
            user.setStatus(UserStatus.ACTIVE);
            users.save(user);
        }

        auditService.log(userId, deviceId, AuditEvent.OTP_OK, ip, null);

        boolean hasTrustedDevice = userDevices.stream().anyMatch(Device::isTrusted);
        if (wasPending && !hasTrustedDevice) {
            deviceService.markTrusted(userId, deviceId, ip);
            SessionTokens tokens = sessions.create(user, deviceId);
            List<String> backupCodes = backupCodeService.generateForUser(userId, deviceId, ip);
            return StepResponse.session(tokens, backupCodes, deviceId);
        }

        return new StepResponse(jwt.issueStepToken(user.getId(), deviceId, Step.QR), Step.QR, deviceId);
    }

    /** Renvoie un nouveau code (au plus un toutes les 60 secondes). */
    @Transactional(noRollbackFor = ApiException.class)
    public void resendOtp(UUID userId) {
        otp.sendCode(loadUser(userId));
    }

    private UUID resolveDevice(UUID userId, DeviceInfo deviceInfo, UUID requestedDeviceId, String ip) {
        UUID owned = ownedDeviceId(userId, requestedDeviceId);
        if (owned != null) {
            deviceService.touch(owned, ip);
            return owned;
        }
        Device registered = deviceService.register(
                userId, deviceInfo.brand(), deviceInfo.model(), deviceInfo.osVersion(), ip);
        return registered.getId();
    }

    private UUID ownedDeviceId(UUID userId, UUID requestedDeviceId) {
        if (requestedDeviceId == null) {
            return null;
        }
        boolean owned = deviceService.listForUser(userId).stream()
                .anyMatch(d -> requestedDeviceId.equals(d.getId()));
        return owned ? requestedDeviceId : null;
    }

    private User loadUser(UUID userId) {
        return users.findById(userId).orElseThrow(this::tokenInvalid);
    }

    private ApiException tokenInvalid() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "TOKEN_INVALID",
                "Session invalide. Recommencez la connexion.");
    }

    private ApiException accountLocked() {
        return new ApiException(HttpStatus.LOCKED, "ACCOUNT_LOCKED",
                "Compte temporairement verrouillé. Réessayez plus tard.");
    }

    private ApiException invalidCredentials() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "Email ou mot de passe incorrect.");
    }
}
