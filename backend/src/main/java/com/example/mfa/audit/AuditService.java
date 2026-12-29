package com.example.mfa.audit;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuditService {

    private final AuditLogRepository auditLogRepository;

    public AuditService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    @Transactional
    public void log(UUID userId, UUID deviceId, AuditEvent event, String ip, String details) {
        Objects.requireNonNull(event, "event must not be null");
        AuditLog entry = new AuditLog(userId, deviceId, event, ip, details);
        auditLogRepository.save(entry);
    }

    @Transactional(readOnly = true)
    public long countRecent(UUID userId, AuditEvent event, Instant since) {
        Objects.requireNonNull(userId, "userId must not be null");
        Objects.requireNonNull(event, "event must not be null");
        Objects.requireNonNull(since, "since must not be null");
        return auditLogRepository.countByUserIdAndEventAndCreatedAtAfter(userId, event, since);
    }

    @Transactional(readOnly = true)
    public Page<AuditLog> listForUser(UUID userId, AuditEvent event, Pageable pageable) {
        Objects.requireNonNull(userId, "userId must not be null");
        Objects.requireNonNull(pageable, "pageable must not be null");
        return auditLogRepository.findForUser(userId, event, pageable);
    }

    @Transactional(readOnly = true)
    public Page<AuditLog> listAll(UUID userId, AuditEvent event, Pageable pageable) {
        Objects.requireNonNull(pageable, "pageable must not be null");
        if (userId != null && event != null) {
            return auditLogRepository.findByUserIdAndEventOrderByCreatedAtDesc(userId, event, pageable);
        }
        if (userId != null) {
            return auditLogRepository.findByUserIdOrderByCreatedAtDesc(userId, pageable);
        }
        if (event != null) {
            return auditLogRepository.findByEventOrderByCreatedAtDesc(event, pageable);
        }
        return auditLogRepository.findAllByOrderByCreatedAtDesc(pageable);
    }
}
