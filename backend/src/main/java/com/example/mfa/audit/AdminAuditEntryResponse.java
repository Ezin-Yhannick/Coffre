package com.example.mfa.audit;

import java.time.Instant;
import java.util.UUID;

public record AdminAuditEntryResponse(
        Long id,
        UUID userId,
        AuditEvent event,
        UUID deviceId,
        String ip,
        String details,
        Instant createdAt) {

    public static AdminAuditEntryResponse from(AuditLog log) {
        return new AdminAuditEntryResponse(
                log.getId(),
                log.getUserId(),
                log.getEvent(),
                log.getDeviceId(),
                log.getIp(),
                log.getDetails(),
                log.getCreatedAt());
    }
}
