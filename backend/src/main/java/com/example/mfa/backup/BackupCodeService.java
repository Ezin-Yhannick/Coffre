package com.example.mfa.backup;

import com.example.mfa.audit.AuditEvent;
import com.example.mfa.audit.AuditService;
import com.example.mfa.common.ApiException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BackupCodeService {

    static final String ALPHABET = "ABCDEFGHJKMNPQRSTVWXYZ23456789";
    static final int CODE_COUNT = 10;
    static final int GROUP_LENGTH = 4;
    static final int GROUP_COUNT = 3;
    static final int CODE_LENGTH = GROUP_LENGTH * GROUP_COUNT;
    static final int MAX_FAILED_ATTEMPTS = 5;
    static final Duration LOCK_WINDOW = Duration.ofMinutes(15);
    private static final int MIN_BCRYPT_STRENGTH = 4;
    private static final int MAX_BCRYPT_STRENGTH = 15;

    private final BackupCodeRepository backupCodeRepository;
    private final AuditService auditService;
    private final BCryptPasswordEncoder passwordEncoder;
    private final SecureRandom secureRandom = new SecureRandom();

    public BackupCodeService(
            BackupCodeRepository backupCodeRepository,
            AuditService auditService,
            @Value("${app.backup.bcrypt-strength:10}") int strength) {
        this.backupCodeRepository = Objects.requireNonNull(
                backupCodeRepository, "backupCodeRepository must not be null");
        this.auditService = Objects.requireNonNull(
                auditService, "auditService must not be null");
        if (strength < MIN_BCRYPT_STRENGTH || strength > MAX_BCRYPT_STRENGTH) {
            throw new IllegalArgumentException(
                    "bcrypt strength must be between " + MIN_BCRYPT_STRENGTH + " and " + MAX_BCRYPT_STRENGTH);
        }
        this.passwordEncoder = new BCryptPasswordEncoder(strength);
    }

    @Transactional
    public List<String> generateForUser(UUID userId, UUID deviceId, String ip) {
        Objects.requireNonNull(userId, "userId must not be null");

        backupCodeRepository.deleteByUserId(userId);

        Set<String> seenNormalized = new HashSet<>();
        List<String> plaintextCodes = new ArrayList<>(CODE_COUNT);
        List<BackupCode> entities = new ArrayList<>(CODE_COUNT);

        while (plaintextCodes.size() < CODE_COUNT) {
            String raw = generateRawCode();
            if (!seenNormalized.add(raw)) {
                continue;
            }
            plaintextCodes.add(formatCode(raw));
            entities.add(new BackupCode(userId, passwordEncoder.encode(raw)));
        }

        backupCodeRepository.saveAll(entities);
        auditService.log(userId, deviceId, AuditEvent.BACKUP_CODES_GENERATED, ip, null);
        return List.copyOf(plaintextCodes);
    }

    static String normalize(String code) {
        if (code == null) {
            return null;
        }
        String normalized = code.trim()
                .toUpperCase(Locale.ROOT)
                .replace("-", "")
                .replace(" ", "");
        if (normalized.length() != CODE_LENGTH) {
            return null;
        }
        for (int i = 0; i < normalized.length(); i++) {
            if (ALPHABET.indexOf(normalized.charAt(i)) < 0) {
                return null;
            }
        }
        return normalized;
    }

    @Transactional(noRollbackFor = ApiException.class)
    public boolean consume(UUID userId, UUID deviceId, String code, String ip) {
        Objects.requireNonNull(userId, "userId must not be null");

        long recentFailures = auditService.countRecent(
                userId, AuditEvent.BACKUP_CODE_FAILED, Instant.now().minus(LOCK_WINDOW));
        if (recentFailures >= MAX_FAILED_ATTEMPTS) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "BACKUP_CODE_LOCKED",
                    "Trop de tentatives. Réessayez plus tard.");
        }

        String normalized = normalize(code);
        if (normalized == null) {
            auditService.log(userId, deviceId, AuditEvent.BACKUP_CODE_FAILED, ip, null);
            return false;
        }

        List<BackupCode> unusedCodes = backupCodeRepository.findByUserIdAndUsedFalse(userId);
        for (BackupCode candidate : unusedCodes) {
            if (passwordEncoder.matches(normalized, candidate.getCodeHash())) {
                int updated = backupCodeRepository.markUsedIfUnused(candidate.getId());
                if (updated == 1) {
                    auditService.log(userId, deviceId, AuditEvent.BACKUP_CODE_USED, ip, null);
                    return true;
                }
                auditService.log(userId, deviceId, AuditEvent.BACKUP_CODE_FAILED, ip, null);
                return false;
            }
        }

        auditService.log(userId, deviceId, AuditEvent.BACKUP_CODE_FAILED, ip, null);
        return false;
    }

    @Transactional(readOnly = true)
    public long remaining(UUID userId) {
        Objects.requireNonNull(userId, "userId must not be null");
        return backupCodeRepository.countByUserIdAndUsedFalse(userId);
    }

    private String generateRawCode() {
        StringBuilder sb = new StringBuilder(CODE_LENGTH);
        for (int i = 0; i < CODE_LENGTH; i++) {
            sb.append(ALPHABET.charAt(secureRandom.nextInt(ALPHABET.length())));
        }
        return sb.toString();
    }

    private static String formatCode(String raw) {
        return raw.substring(0, GROUP_LENGTH)
                + "-"
                + raw.substring(GROUP_LENGTH, GROUP_LENGTH * 2)
                + "-"
                + raw.substring(GROUP_LENGTH * 2, CODE_LENGTH);
    }
}
