package com.example.mfa.audit;

import java.time.Instant;
import java.util.UUID;

public record AuditEntryResponse(
        Long id,
        AuditEvent event,
        UUID deviceId,
        String ip,
        String details,
        Instant createdAt) {

    public static AuditEntryResponse from(AuditLog log) {
        return new AuditEntryResponse(
                log.getId(),
                log.getEvent(),
                log.getDeviceId(),
                log.getIp(),
                log.getDetails(),
                log.getCreatedAt());
    }
}
