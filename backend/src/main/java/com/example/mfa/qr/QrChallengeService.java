package com.example.mfa.qr;

import com.example.mfa.audit.AuditEvent;
import com.example.mfa.audit.AuditService;
import com.example.mfa.device.DeviceNotFoundException;
import com.example.mfa.device.DeviceService;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.Objects;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class QrChallengeService {

    private static final String PAYLOAD_VERSION = "v1";
    private static final String HMAC_ALGORITHM = "HmacSHA256";
    private static final int NONCE_BYTE_LENGTH = 32;
    private static final int MIN_SECRET_LENGTH = 32;
    private static final String INVALID_CHALLENGE_MESSAGE = "Invalid or expired QR challenge";

    private final Clock clock;
    private final DeviceService deviceService;
    private final AuditService auditService;
    private final ApplicationEventPublisher eventPublisher;
    private final QrChallengeRepository qrChallengeRepository;
    private final long ttlSeconds;
    private final SecretKeySpec signingKey;
    private final SecureRandom secureRandom = new SecureRandom();

    public QrChallengeService(
            Clock clock,
            DeviceService deviceService,
            AuditService auditService,
            ApplicationEventPublisher eventPublisher,
            QrChallengeRepository qrChallengeRepository,
            @Value("${app.qr.ttl-seconds:60}") long ttlSeconds,
            @Value("${app.qr.secret:${app.jwt.secret}}") String secret) {
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
        this.deviceService = Objects.requireNonNull(deviceService, "deviceService must not be null");
        this.auditService = Objects.requireNonNull(auditService, "auditService must not be null");
        this.eventPublisher = Objects.requireNonNull(eventPublisher, "eventPublisher must not be null");
        this.qrChallengeRepository = Objects.requireNonNull(qrChallengeRepository, "qrChallengeRepository must not be null");
        if (ttlSeconds <= 0) {
            throw new IllegalArgumentException("ttlSeconds must be positive");
        }
        if (secret == null || secret.isBlank() || secret.length() < MIN_SECRET_LENGTH) {
            throw new IllegalArgumentException("QR signing secret must be at least 32 characters");
        }
        this.ttlSeconds = ttlSeconds;
        this.signingKey = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), HMAC_ALGORITHM);
    }

    @Transactional
    public QrChallengeResponse create(UUID userId, UUID requestingDeviceId, String ip) {
        Objects.requireNonNull(userId, "userId must not be null");
        Objects.requireNonNull(requestingDeviceId, "requestingDeviceId must not be null");

        boolean ownedByUser = deviceService.listForUser(userId).stream()
                .anyMatch(device -> requestingDeviceId.equals(device.getId()));
        if (!ownedByUser) {
            throw new DeviceNotFoundException(requestingDeviceId);
        }

        qrChallengeRepository.expirePendingByRequestingDeviceId(requestingDeviceId);

        UUID challengeId = UUID.randomUUID();
        String nonce = generateNonce();
        Instant now = clock.instant();
        Instant expiresAt = now.truncatedTo(ChronoUnit.SECONDS).plusSeconds(ttlSeconds);
        long expiresAtEpochSeconds = expiresAt.getEpochSecond();

        String signature = sign(challengeId, nonce, expiresAtEpochSeconds, requestingDeviceId);
        String payload = PAYLOAD_VERSION + "." + challengeId + "." + nonce + "." + expiresAtEpochSeconds + "." + signature;

        QrChallenge challenge = new QrChallenge(
                challengeId,
                userId,
                requestingDeviceId,
                nonce,
                QrStatus.PENDING,
                expiresAt,
                now);
        qrChallengeRepository.save(challenge);

        auditService.log(userId, requestingDeviceId, AuditEvent.QR_CREATED, ip, null);
        return new QrChallengeResponse(challengeId, payload, expiresAt);
    }

    @Transactional
    public void approve(UUID approverUserId, UUID approverDeviceId, String payload, boolean approve, String ip) {
        Objects.requireNonNull(approverUserId, "approverUserId must not be null");
        Objects.requireNonNull(approverDeviceId, "approverDeviceId must not be null");

        ParsedPayload parsed = parsePayload(payload);
        QrChallenge challenge = qrChallengeRepository.findById(parsed.challengeId())
                .orElseThrow(() -> new InvalidQrChallengeException(INVALID_CHALLENGE_MESSAGE));

        String expectedSignature = sign(
                challenge.getId(),
                challenge.getNonce(),
                challenge.getExpiresAt().getEpochSecond(),
                challenge.getRequestingDeviceId());

        boolean nonceMatches = constantTimeEquals(challenge.getNonce(), parsed.nonce());
        boolean expiryMatches = challenge.getExpiresAt().getEpochSecond() == parsed.expiresAtEpochSeconds();
        boolean signatureMatches = constantTimeEquals(expectedSignature, parsed.signature());

        if (!nonceMatches || !expiryMatches || !signatureMatches) {
            throw new InvalidQrChallengeException(INVALID_CHALLENGE_MESSAGE);
        }

        Instant now = clock.instant();
        if (!challenge.getExpiresAt().isAfter(now)) {
            throw new InvalidQrChallengeException(INVALID_CHALLENGE_MESSAGE);
        }

        if (!approverUserId.equals(challenge.getUserId())
                || approverDeviceId.equals(challenge.getRequestingDeviceId())
                || !deviceService.isTrusted(approverUserId, approverDeviceId)) {
            throw new UntrustedApproverException("Approver is not trusted for this challenge");
        }

        QrStatus targetStatus = approve ? QrStatus.APPROVED : QrStatus.DENIED;
        int updated = qrChallengeRepository.updatePendingDecision(
                challenge.getId(),
                targetStatus,
                approverDeviceId,
                now);
        if (updated != 1) {
            throw new InvalidQrChallengeException(INVALID_CHALLENGE_MESSAGE);
        }

        AuditEvent auditEvent = approve ? AuditEvent.QR_APPROVED : AuditEvent.QR_DENIED;
        auditService.log(challenge.getUserId(), approverDeviceId, auditEvent, ip, null);
        eventPublisher.publishEvent(new QrDecisionEvent(challenge.getId(), challenge.getUserId(), targetStatus));
    }

    // Runs in a new transaction because AFTER_COMMIT listeners execute outside the committed decision transaction.
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean consumeApproved(UUID challengeId, UUID userId, UUID requestingDeviceId) {
        Objects.requireNonNull(challengeId, "challengeId must not be null");
        Objects.requireNonNull(userId, "userId must not be null");
        Objects.requireNonNull(requestingDeviceId, "requestingDeviceId must not be null");
        return qrChallengeRepository.markUsedIfApproved(
                challengeId,
                userId,
                requestingDeviceId,
                clock.instant()) == 1;
    }

    @Transactional(readOnly = true)
    public QrStatus statusOf(UUID challengeId, UUID userId, UUID requestingDeviceId) {
        Objects.requireNonNull(challengeId, "challengeId must not be null");
        Objects.requireNonNull(userId, "userId must not be null");
        Objects.requireNonNull(requestingDeviceId, "requestingDeviceId must not be null");
        QrChallenge challenge = qrChallengeRepository.findById(challengeId)
                .filter(found -> userId.equals(found.getUserId())
                        && requestingDeviceId.equals(found.getRequestingDeviceId()))
                .orElseThrow(() -> new InvalidQrChallengeException(INVALID_CHALLENGE_MESSAGE));
        if (challenge.getStatus() == QrStatus.PENDING && !challenge.getExpiresAt().isAfter(clock.instant())) {
            return QrStatus.EXPIRED;
        }
        return challenge.getStatus();
    }

    private String generateNonce() {
        byte[] bytes = new byte[NONCE_BYTE_LENGTH];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String sign(UUID challengeId, String nonce, long expiresAtEpochSeconds, UUID requestingDeviceId) {
        String message = challengeId + "|" + nonce + "|" + expiresAtEpochSeconds + "|" + requestingDeviceId;
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(signingKey);
            byte[] rawHmac = mac.doFinal(message.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(rawHmac);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Failed to compute HMAC-SHA256 signature", ex);
        }
    }

    private ParsedPayload parsePayload(String payload) {
        if (payload == null || payload.isBlank()) {
            throw new InvalidQrChallengeException(INVALID_CHALLENGE_MESSAGE);
        }
        String[] parts = payload.split("\\.", -1);
        if (parts.length != 5 || !PAYLOAD_VERSION.equals(parts[0]) || parts[2].isEmpty() || parts[4].isEmpty()) {
            throw new InvalidQrChallengeException(INVALID_CHALLENGE_MESSAGE);
        }
        UUID challengeId;
        try {
            challengeId = UUID.fromString(parts[1]);
        } catch (IllegalArgumentException ex) {
            throw new InvalidQrChallengeException(INVALID_CHALLENGE_MESSAGE);
        }
        if (!challengeId.toString().equals(parts[1])) {
            throw new InvalidQrChallengeException(INVALID_CHALLENGE_MESSAGE);
        }
        long expiresAtEpochSeconds;
        try {
            expiresAtEpochSeconds = Long.parseLong(parts[3]);
        } catch (NumberFormatException ex) {
            throw new InvalidQrChallengeException(INVALID_CHALLENGE_MESSAGE);
        }
        return new ParsedPayload(challengeId, parts[2], expiresAtEpochSeconds, parts[4]);
    }

    private static boolean constantTimeEquals(String expected, String actual) {
        if (expected == null || actual == null) {
            return false;
        }
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                actual.getBytes(StandardCharsets.UTF_8));
    }

    private record ParsedPayload(UUID challengeId, String nonce, long expiresAtEpochSeconds, String signature) {
    }
}
