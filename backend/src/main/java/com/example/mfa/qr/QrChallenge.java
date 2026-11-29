package com.example.mfa.qr;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "qr_challenges")
public class QrChallenge {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Column(name = "requesting_device_id", nullable = false, updatable = false)
    private UUID requestingDeviceId;

    @Column(name = "nonce", nullable = false, unique = true, length = 255)
    private String nonce;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private QrStatus status;

    @Column(name = "approved_by_device")
    private UUID approvedByDevice;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected QrChallenge() {
    }

    public QrChallenge(
            UUID id,
            UUID userId,
            UUID requestingDeviceId,
            String nonce,
            QrStatus status,
            Instant expiresAt,
            Instant createdAt) {
        this.id = id != null ? id : UUID.randomUUID();
        this.userId = userId;
        this.requestingDeviceId = requestingDeviceId;
        this.nonce = nonce;
        this.status = status != null ? status : QrStatus.PENDING;
        this.expiresAt = expiresAt;
        this.createdAt = createdAt;
    }

    public QrChallenge(
            UUID userId,
            UUID requestingDeviceId,
            String nonce,
            Instant expiresAt,
            Instant createdAt) {
        this(UUID.randomUUID(), userId, requestingDeviceId, nonce, QrStatus.PENDING, expiresAt, createdAt);
    }

    @PrePersist
    void onCreate() {
        if (id == null) {
            id = UUID.randomUUID();
        }
        if (status == null) {
            status = QrStatus.PENDING;
        }
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public UUID getUserId() {
        return userId;
    }

    public void setUserId(UUID userId) {
        this.userId = userId;
    }

    public UUID getRequestingDeviceId() {
        return requestingDeviceId;
    }

    public void setRequestingDeviceId(UUID requestingDeviceId) {
        this.requestingDeviceId = requestingDeviceId;
    }

    public String getNonce() {
        return nonce;
    }

    public void setNonce(String nonce) {
        this.nonce = nonce;
    }

    public QrStatus getStatus() {
        return status;
    }

    public void setStatus(QrStatus status) {
        this.status = status;
    }

    public UUID getApprovedByDevice() {
        return approvedByDevice;
    }

    public void setApprovedByDevice(UUID approvedByDevice) {
        this.approvedByDevice = approvedByDevice;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(Instant expiresAt) {
        this.expiresAt = expiresAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }
}
