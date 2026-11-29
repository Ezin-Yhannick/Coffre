package com.example.mfa.qr;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.example.mfa.audit.AuditEvent;
import com.example.mfa.audit.AuditService;
import com.example.mfa.device.Device;
import com.example.mfa.device.DeviceNotFoundException;
import com.example.mfa.device.DeviceService;
import java.lang.reflect.Method;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@ExtendWith(MockitoExtension.class)
class QrChallengeServiceTest {

    private static final long TTL_SECONDS = 60L;
    private static final String TEST_SECRET = "test-qr-hmac-secret-at-least-32-bytes";
    private static final Instant BASE_TIME = Instant.parse("2026-11-29T12:00:00Z");

    @Mock
    private DeviceService deviceService;

    @Mock
    private AuditService auditService;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @Mock
    private QrChallengeRepository qrChallengeRepository;

    private MutableClock clock;
    private QrChallengeService qrChallengeService;

    @BeforeEach
    void setUp() {
        clock = new MutableClock(BASE_TIME);
        qrChallengeService = new QrChallengeService(
                clock,
                deviceService,
                auditService,
                eventPublisher,
                qrChallengeRepository,
                TTL_SECONDS,
                TEST_SECRET);
    }

    @Test
    void createProducesValidPayloadExpiresPreviousPendingAndLogsAudit() {
        UUID userId = UUID.randomUUID();
        UUID requestingDeviceId = UUID.randomUUID();
        Device device = ownedDevice(userId, requestingDeviceId, false);
        when(deviceService.listForUser(userId)).thenReturn(List.of(device));
        when(qrChallengeRepository.save(any(QrChallenge.class))).thenAnswer(inv -> inv.getArgument(0));

        QrChallengeResponse first = qrChallengeService.create(userId, requestingDeviceId, "192.0.2.10");
        QrChallengeResponse second = qrChallengeService.create(userId, requestingDeviceId, "192.0.2.10");

        assertThat(first.challengeId()).isNotNull();
        assertThat(second.challengeId()).isNotNull();
        assertThat(second.challengeId()).isNotEqualTo(first.challengeId());
        assertThat(first.expiresAt()).isEqualTo(BASE_TIME.plusSeconds(TTL_SECONDS));

        String[] firstParts = first.payload().split("\\.", -1);
        assertThat(firstParts).hasSize(5);
        assertThat(firstParts[0]).isEqualTo("v1");
        assertThat(firstParts[1]).isEqualTo(first.challengeId().toString());
        assertThat(firstParts[2]).isNotBlank();
        assertThat(firstParts[3]).isEqualTo(String.valueOf(first.expiresAt().getEpochSecond()));
        assertThat(firstParts[4]).isNotBlank();

        assertThat(first.payload()).doesNotContain(userId.toString());
        assertThat(first.payload()).doesNotContain(requestingDeviceId.toString());

        InOrder order = inOrder(qrChallengeRepository, auditService);
        order.verify(qrChallengeRepository).expirePendingByRequestingDeviceId(requestingDeviceId);
        order.verify(qrChallengeRepository).save(any(QrChallenge.class));
        order.verify(auditService).log(eq(userId), eq(requestingDeviceId), eq(AuditEvent.QR_CREATED), eq("192.0.2.10"), isNull());

        verify(qrChallengeRepository, times(2)).expirePendingByRequestingDeviceId(requestingDeviceId);
        ArgumentCaptor<QrChallenge> savedCaptor = ArgumentCaptor.forClass(QrChallenge.class);
        verify(qrChallengeRepository, times(2)).save(savedCaptor.capture());
        QrChallenge firstSaved = savedCaptor.getAllValues().get(0);
        assertThat(firstSaved.getId()).isEqualTo(first.challengeId());
        assertThat(firstSaved.getUserId()).isEqualTo(userId);
        assertThat(firstSaved.getRequestingDeviceId()).isEqualTo(requestingDeviceId);
        assertThat(firstSaved.getStatus()).isEqualTo(QrStatus.PENDING);
        assertThat(firstSaved.getExpiresAt()).isEqualTo(BASE_TIME.plusSeconds(TTL_SECONDS));
        assertThat(firstSaved.getCreatedAt()).isEqualTo(BASE_TIME);
    }

    @Test
    void createWithDeviceOwnedByAnotherUserThrowsDeviceNotFoundException() {
        UUID userId = UUID.randomUUID();
        UUID otherUsersDeviceId = UUID.randomUUID();
        UUID ownDeviceId = UUID.randomUUID();
        when(deviceService.listForUser(userId)).thenReturn(List.of(ownedDevice(userId, ownDeviceId, true)));

        assertThatThrownBy(() -> qrChallengeService.create(userId, otherUsersDeviceId, "192.0.2.10"))
                .isInstanceOf(DeviceNotFoundException.class);

        verifyNoInteractions(qrChallengeRepository, auditService, eventPublisher);
    }

    @Test
    void approveSuccessUpdatesToApprovedLogsAuditAndPublishesEvent() {
        UUID userId = UUID.randomUUID();
        UUID requestingDeviceId = UUID.randomUUID();
        UUID approverDeviceId = UUID.randomUUID();

        CreatedChallenge created = createStoredChallenge(userId, requestingDeviceId);
        when(qrChallengeRepository.findById(created.challenge().getId())).thenReturn(Optional.of(created.challenge()));
        when(deviceService.isTrusted(userId, approverDeviceId)).thenReturn(true);
        when(qrChallengeRepository.updatePendingDecision(
                created.challenge().getId(), QrStatus.APPROVED, approverDeviceId, BASE_TIME))
                .thenReturn(1);

        qrChallengeService.approve(userId, approverDeviceId, created.payload(), true, "198.51.100.20");

        verify(qrChallengeRepository).updatePendingDecision(
                created.challenge().getId(), QrStatus.APPROVED, approverDeviceId, BASE_TIME);
        verify(auditService).log(eq(userId), eq(approverDeviceId), eq(AuditEvent.QR_APPROVED), eq("198.51.100.20"), isNull());
        verify(eventPublisher).publishEvent(new QrDecisionEvent(created.challenge().getId(), userId, QrStatus.APPROVED));
    }

    @Test
    void approveWithDenyFlagUpdatesToDeniedLogsAuditAndPublishesEvent() {
        UUID userId = UUID.randomUUID();
        UUID requestingDeviceId = UUID.randomUUID();
        UUID approverDeviceId = UUID.randomUUID();

        CreatedChallenge created = createStoredChallenge(userId, requestingDeviceId);
        when(qrChallengeRepository.findById(created.challenge().getId())).thenReturn(Optional.of(created.challenge()));
        when(deviceService.isTrusted(userId, approverDeviceId)).thenReturn(true);
        when(qrChallengeRepository.updatePendingDecision(
                created.challenge().getId(), QrStatus.DENIED, approverDeviceId, BASE_TIME))
                .thenReturn(1);

        qrChallengeService.approve(userId, approverDeviceId, created.payload(), false, "198.51.100.21");

        verify(qrChallengeRepository).updatePendingDecision(
                created.challenge().getId(), QrStatus.DENIED, approverDeviceId, BASE_TIME);
        verify(auditService).log(eq(userId), eq(approverDeviceId), eq(AuditEvent.QR_DENIED), eq("198.51.100.21"), isNull());
        verify(eventPublisher).publishEvent(new QrDecisionEvent(created.challenge().getId(), userId, QrStatus.DENIED));
    }

    @Test
    void approveRejectsTamperedMalformedOrExpiredPayloadsWithIdenticalMessage() {
        UUID userId = UUID.randomUUID();
        UUID requestingDeviceId = UUID.randomUUID();
        UUID approverDeviceId = UUID.randomUUID();

        CreatedChallenge created = createStoredChallenge(userId, requestingDeviceId);
        String[] parts = created.payload().split("\\.", -1);

        String tamperedSignature = parts[0] + "." + parts[1] + "." + parts[2] + "." + parts[3] + "."
                + flipFirstChar(parts[4]);
        String tamperedNonce = parts[0] + "." + parts[1] + "." + flipFirstChar(parts[2]) + "." + parts[3] + "."
                + parts[4];
        String malformedPayload = "not-a-valid-payload";

        when(qrChallengeRepository.findById(created.challenge().getId())).thenReturn(Optional.of(created.challenge()));

        String msgMalformed = captureInvalidChallengeMessage(
                () -> qrChallengeService.approve(userId, approverDeviceId, malformedPayload, true, "198.51.100.20"));
        String msgTamperedSig = captureInvalidChallengeMessage(
                () -> qrChallengeService.approve(userId, approverDeviceId, tamperedSignature, true, "198.51.100.20"));
        String msgTamperedNonce = captureInvalidChallengeMessage(
                () -> qrChallengeService.approve(userId, approverDeviceId, tamperedNonce, true, "198.51.100.20"));

        clock.setInstant(BASE_TIME.plusSeconds(TTL_SECONDS + 1));
        String msgExpired = captureInvalidChallengeMessage(
                () -> qrChallengeService.approve(userId, approverDeviceId, created.payload(), true, "198.51.100.20"));

        assertThat(msgTamperedSig).isEqualTo(msgMalformed);
        assertThat(msgTamperedNonce).isEqualTo(msgMalformed);
        assertThat(msgExpired).isEqualTo(msgMalformed);

        verify(qrChallengeRepository, never()).updatePendingDecision(any(), any(), any(), any());
        verifyNoInteractions(eventPublisher);
    }

    @Test
    void approveByDifferentUserUntrustedDeviceOrRequestingDeviceThrowsUntrustedApproverException() {
        UUID ownerId = UUID.randomUUID();
        UUID anotherUserId = UUID.randomUUID();
        UUID requestingDeviceId = UUID.randomUUID();
        UUID untrustedDeviceId = UUID.randomUUID();
        UUID anotherUsersDeviceId = UUID.randomUUID();

        CreatedChallenge created = createStoredChallenge(ownerId, requestingDeviceId);
        when(qrChallengeRepository.findById(created.challenge().getId())).thenReturn(Optional.of(created.challenge()));
        when(deviceService.isTrusted(ownerId, untrustedDeviceId)).thenReturn(false);

        assertThatThrownBy(() -> qrChallengeService.approve(
                anotherUserId, anotherUsersDeviceId, created.payload(), true, "198.51.100.30"))
                .isInstanceOf(UntrustedApproverException.class);

        assertThatThrownBy(() -> qrChallengeService.approve(
                ownerId, untrustedDeviceId, created.payload(), true, "198.51.100.30"))
                .isInstanceOf(UntrustedApproverException.class);

        assertThatThrownBy(() -> qrChallengeService.approve(
                ownerId, requestingDeviceId, created.payload(), true, "198.51.100.30"))
                .isInstanceOf(UntrustedApproverException.class);

        verify(qrChallengeRepository, never()).updatePendingDecision(any(), any(), any(), any());
        verifyNoInteractions(eventPublisher);
    }

    @Test
    void approveReplayWhenAtomicUpdateReturnsZeroThrowsInvalidQrChallengeException() {
        UUID userId = UUID.randomUUID();
        UUID requestingDeviceId = UUID.randomUUID();
        UUID approverDeviceId = UUID.randomUUID();

        CreatedChallenge created = createStoredChallenge(userId, requestingDeviceId);
        when(qrChallengeRepository.findById(created.challenge().getId())).thenReturn(Optional.of(created.challenge()));
        when(deviceService.isTrusted(userId, approverDeviceId)).thenReturn(true);
        when(qrChallengeRepository.updatePendingDecision(
                created.challenge().getId(), QrStatus.APPROVED, approverDeviceId, BASE_TIME))
                .thenReturn(0);

        assertThatThrownBy(() -> qrChallengeService.approve(
                userId, approverDeviceId, created.payload(), true, "198.51.100.40"))
                .isInstanceOf(InvalidQrChallengeException.class);

        verifyNoInteractions(eventPublisher);
        verify(auditService, never()).log(any(), any(), eq(AuditEvent.QR_APPROVED), any(), any());
    }

    @Test
    void consumeApprovedReturnsTrueOnceThenFalse() {
        UUID challengeId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID requestingDeviceId = UUID.randomUUID();
        when(qrChallengeRepository.markUsedIfApproved(challengeId, userId, requestingDeviceId, BASE_TIME))
                .thenReturn(1, 0);

        assertThat(qrChallengeService.consumeApproved(challengeId, userId, requestingDeviceId)).isTrue();
        assertThat(qrChallengeService.consumeApproved(challengeId, userId, requestingDeviceId)).isFalse();
        verify(qrChallengeRepository, times(2))
                .markUsedIfApproved(challengeId, userId, requestingDeviceId, BASE_TIME);
    }

    @Test
    void consumeApprovedPassesRequestingDeviceIdAndClockInstantToRepository() {
        UUID challengeId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID requestingDeviceId = UUID.randomUUID();
        Instant currentInstant = BASE_TIME.plusSeconds(25);
        clock.setInstant(currentInstant);
        when(qrChallengeRepository.markUsedIfApproved(challengeId, userId, requestingDeviceId, currentInstant))
                .thenReturn(1);

        boolean consumed = qrChallengeService.consumeApproved(challengeId, userId, requestingDeviceId);

        assertThat(consumed).isTrue();
        verify(qrChallengeRepository).markUsedIfApproved(challengeId, userId, requestingDeviceId, currentInstant);
    }

    @Test
    void consumeApprovedRequiresNewTransactionPropagation() throws NoSuchMethodException {
        Method method = QrChallengeService.class.getMethod(
                "consumeApproved", UUID.class, UUID.class, UUID.class);
        Transactional transactional = method.getAnnotation(Transactional.class);

        assertThat(transactional).isNotNull();
        assertThat(transactional.propagation()).isEqualTo(Propagation.REQUIRES_NEW);
    }

    @Test
    void statusOfReturnsPendingBeforeExpirationAndExpiredAfterExpiration() {
        UUID userId = UUID.randomUUID();
        UUID requestingDeviceId = UUID.randomUUID();
        CreatedChallenge created = createStoredChallenge(userId, requestingDeviceId);
        when(qrChallengeRepository.findById(created.challenge().getId())).thenReturn(Optional.of(created.challenge()));

        assertThat(qrChallengeService.statusOf(created.challenge().getId(), userId, requestingDeviceId))
                .isEqualTo(QrStatus.PENDING);

        clock.setInstant(BASE_TIME.plusSeconds(TTL_SECONDS + 1));
        assertThat(qrChallengeService.statusOf(created.challenge().getId(), userId, requestingDeviceId))
                .isEqualTo(QrStatus.EXPIRED);
    }

    @Test
    void statusOfForMissingForeignOrDifferentDeviceChallengeThrowsIdenticalInvalidQrChallengeException() {
        UUID userId = UUID.randomUUID();
        UUID otherUserId = UUID.randomUUID();
        UUID requestingDeviceId = UUID.randomUUID();
        UUID otherDeviceId = UUID.randomUUID();
        UUID missingChallengeId = UUID.randomUUID();
        UUID foreignChallengeId = UUID.randomUUID();
        UUID ownChallengeId = UUID.randomUUID();

        QrChallenge foreignChallenge = new QrChallenge(
                foreignChallengeId,
                otherUserId,
                requestingDeviceId,
                "nonce-foreign",
                QrStatus.PENDING,
                BASE_TIME.plusSeconds(TTL_SECONDS),
                BASE_TIME);
        QrChallenge ownChallenge = new QrChallenge(
                ownChallengeId,
                userId,
                requestingDeviceId,
                "nonce-own",
                QrStatus.PENDING,
                BASE_TIME.plusSeconds(TTL_SECONDS),
                BASE_TIME);

        when(qrChallengeRepository.findById(missingChallengeId)).thenReturn(Optional.empty());
        when(qrChallengeRepository.findById(foreignChallengeId)).thenReturn(Optional.of(foreignChallenge));
        when(qrChallengeRepository.findById(ownChallengeId)).thenReturn(Optional.of(ownChallenge));

        String missingMessage = captureInvalidChallengeMessage(
                () -> qrChallengeService.statusOf(missingChallengeId, userId, requestingDeviceId));
        String foreignMessage = captureInvalidChallengeMessage(
                () -> qrChallengeService.statusOf(foreignChallengeId, userId, requestingDeviceId));
        String differentDeviceMessage = captureInvalidChallengeMessage(
                () -> qrChallengeService.statusOf(ownChallengeId, userId, otherDeviceId));

        assertThat(foreignMessage).isEqualTo(missingMessage);
        assertThat(differentDeviceMessage).isEqualTo(missingMessage);
    }

    @Test
    void createTruncatesExpiresAtToSecondsWhileKeepingCreatedAtPrecision() {
        Instant subSecondNow = Instant.parse("2026-11-29T12:00:00.750Z");
        Instant expectedExpiresAt = Instant.parse("2026-11-29T12:01:00Z");
        clock.setInstant(subSecondNow);

        UUID userId = UUID.randomUUID();
        UUID requestingDeviceId = UUID.randomUUID();
        when(deviceService.listForUser(userId)).thenReturn(List.of(ownedDevice(userId, requestingDeviceId, false)));
        ArgumentCaptor<QrChallenge> captor = ArgumentCaptor.forClass(QrChallenge.class);
        when(qrChallengeRepository.save(captor.capture())).thenAnswer(inv -> inv.getArgument(0));

        QrChallengeResponse response = qrChallengeService.create(userId, requestingDeviceId, "192.0.2.10");

        assertThat(response.expiresAt()).isEqualTo(expectedExpiresAt);
        QrChallenge saved = captor.getValue();
        assertThat(saved.getExpiresAt()).isEqualTo(expectedExpiresAt);
        assertThat(saved.getCreatedAt()).isEqualTo(subSecondNow);
    }

    @Test
    void challengeIsExpiredAtExactExpirationBoundary() {
        UUID userId = UUID.randomUUID();
        UUID requestingDeviceId = UUID.randomUUID();
        UUID approverDeviceId = UUID.randomUUID();
        CreatedChallenge created = createStoredChallenge(userId, requestingDeviceId);
        when(qrChallengeRepository.findById(created.challenge().getId())).thenReturn(Optional.of(created.challenge()));

        clock.setInstant(created.challenge().getExpiresAt());

        assertThat(qrChallengeService.statusOf(created.challenge().getId(), userId, requestingDeviceId))
                .isEqualTo(QrStatus.EXPIRED);
        assertThatThrownBy(() -> qrChallengeService.approve(
                userId, approverDeviceId, created.payload(), true, "198.51.100.20"))
                .isInstanceOf(InvalidQrChallengeException.class);
        verify(qrChallengeRepository, never()).updatePendingDecision(any(), any(), any(), any());
    }

    @Test
    void approveForgedOrExpiredPayloadWithUntrustedApproverThrowsInvalidQrChallengeException() {
        UUID ownerId = UUID.randomUUID();
        UUID otherUserId = UUID.randomUUID();
        UUID requestingDeviceId = UUID.randomUUID();
        UUID untrustedDeviceId = UUID.randomUUID();

        CreatedChallenge created = createStoredChallenge(ownerId, requestingDeviceId);
        String[] parts = created.payload().split("\\.", -1);
        String forgedPayload = parts[0] + "." + parts[1] + "." + parts[2] + "." + parts[3] + "."
                + flipFirstChar(parts[4]);
        when(qrChallengeRepository.findById(created.challenge().getId())).thenReturn(Optional.of(created.challenge()));

        assertThatThrownBy(() -> qrChallengeService.approve(
                otherUserId, untrustedDeviceId, forgedPayload, true, "198.51.100.50"))
                .isInstanceOf(InvalidQrChallengeException.class);

        clock.setInstant(created.challenge().getExpiresAt());
        assertThatThrownBy(() -> qrChallengeService.approve(
                otherUserId, requestingDeviceId, created.payload(), true, "198.51.100.50"))
                .isInstanceOf(InvalidQrChallengeException.class);

        verify(deviceService, never()).isTrusted(any(), any());
        verify(qrChallengeRepository, never()).updatePendingDecision(any(), any(), any(), any());
        verifyNoInteractions(eventPublisher);
    }

    @Test
    void constructorRejectsSecretShorterThan32CharactersAndAccepts32Characters() {
        String shortSecret = "a".repeat(31);
        String validSecret = "a".repeat(32);

        assertThatThrownBy(() -> new QrChallengeService(
                clock,
                deviceService,
                auditService,
                eventPublisher,
                qrChallengeRepository,
                TTL_SECONDS,
                shortSecret))
                .isInstanceOf(IllegalArgumentException.class);

        QrChallengeService validService = new QrChallengeService(
                clock,
                deviceService,
                auditService,
                eventPublisher,
                qrChallengeRepository,
                TTL_SECONDS,
                validSecret);
        assertThat(validService).isNotNull();
    }

    private CreatedChallenge createStoredChallenge(UUID userId, UUID requestingDeviceId) {
        Device device = ownedDevice(userId, requestingDeviceId, false);
        when(deviceService.listForUser(userId)).thenReturn(List.of(device));
        ArgumentCaptor<QrChallenge> captor = ArgumentCaptor.forClass(QrChallenge.class);
        when(qrChallengeRepository.save(captor.capture())).thenAnswer(inv -> inv.getArgument(0));

        QrChallengeResponse response = qrChallengeService.create(userId, requestingDeviceId, "192.0.2.1");
        return new CreatedChallenge(captor.getValue(), response.payload());
    }

    private static Device ownedDevice(UUID userId, UUID deviceId, boolean trusted) {
        Device device = new Device(userId, "Google", "Pixel 9", "Android 15", "192.0.2.1");
        device.setId(deviceId);
        device.setTrusted(trusted);
        return device;
    }

    private static String flipFirstChar(String value) {
        char replacement = value.charAt(0) == 'a' ? 'b' : 'a';
        return replacement + value.substring(1);
    }

    private static String captureInvalidChallengeMessage(Runnable action) {
        try {
            action.run();
        } catch (InvalidQrChallengeException ex) {
            return ex.getMessage();
        }
        throw new AssertionError("Expected InvalidQrChallengeException to be thrown");
    }

    private record CreatedChallenge(QrChallenge challenge, String payload) {
    }

    private static final class MutableClock extends Clock {

        private Instant instant;

        private MutableClock(Instant instant) {
            this.instant = instant;
        }

        private void setInstant(Instant instant) {
            this.instant = instant;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return instant;
        }
    }
}
