package com.example.mfa.audit;

import java.time.Instant;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {

    long countByUserIdAndEventAndCreatedAtAfter(UUID userId, AuditEvent event, Instant after);

    Page<AuditLog> findAllByOrderByCreatedAtDesc(Pageable pageable);

    Page<AuditLog> findByEventOrderByCreatedAtDesc(AuditEvent event, Pageable pageable);

    Page<AuditLog> findByUserIdOrderByCreatedAtDesc(UUID userId, Pageable pageable);

    Page<AuditLog> findByUserIdAndEventOrderByCreatedAtDesc(UUID userId, AuditEvent event, Pageable pageable);

    default Page<AuditLog> findForUser(UUID userId, AuditEvent event, Pageable pageable) {
        return event == null
                ? findByUserIdOrderByCreatedAtDesc(userId, pageable)
                : findByUserIdAndEventOrderByCreatedAtDesc(userId, event, pageable);
    }
}
