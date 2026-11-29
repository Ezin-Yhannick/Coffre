package com.example.mfa.audit;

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
    public Page<AuditLog> listForUser(UUID userId, AuditEvent event, Pageable pageable) {
        Objects.requireNonNull(userId, "userId must not be null");
        Objects.requireNonNull(pageable, "pageable must not be null");
        return auditLogRepository.findForUser(userId, event, pageable);
    }
}
