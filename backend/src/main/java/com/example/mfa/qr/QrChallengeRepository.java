package com.example.mfa.qr;

import java.time.Instant;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface QrChallengeRepository extends JpaRepository<QrChallenge, UUID> {

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE QrChallenge q
            SET q.status = :newStatus, q.approvedByDevice = :approvedByDevice
            WHERE q.id = :id
              AND q.status = com.example.mfa.qr.QrStatus.PENDING
              AND q.expiresAt > :now
            """)
    int updatePendingDecision(
            @Param("id") UUID id,
            @Param("newStatus") QrStatus newStatus,
            @Param("approvedByDevice") UUID approvedByDevice,
            @Param("now") Instant now);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE QrChallenge q
            SET q.status = com.example.mfa.qr.QrStatus.USED
            WHERE q.id = :id
              AND q.userId = :userId
              AND q.requestingDeviceId = :requestingDeviceId
              AND q.status = com.example.mfa.qr.QrStatus.APPROVED
              AND q.expiresAt > :now
            """)
    int markUsedIfApproved(
            @Param("id") UUID id,
            @Param("userId") UUID userId,
            @Param("requestingDeviceId") UUID requestingDeviceId,
            @Param("now") Instant now);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE QrChallenge q
            SET q.status = com.example.mfa.qr.QrStatus.EXPIRED
            WHERE q.requestingDeviceId = :requestingDeviceId
              AND q.status = com.example.mfa.qr.QrStatus.PENDING
            """)
    int expirePendingByRequestingDeviceId(@Param("requestingDeviceId") UUID requestingDeviceId);
}
