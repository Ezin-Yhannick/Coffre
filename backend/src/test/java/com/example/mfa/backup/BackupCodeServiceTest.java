package com.example.mfa.backup;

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
import com.example.mfa.common.ApiException;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

@ExtendWith(MockitoExtension.class)
class BackupCodeServiceTest {

    private static final int TEST_STRENGTH = 4;
    private static final Pattern CODE_PATTERN = Pattern.compile(
            "^[ABCDEFGHJKMNPQRSTVWXYZ23456789]{4}-[ABCDEFGHJKMNPQRSTVWXYZ23456789]{4}-[ABCDEFGHJKMNPQRSTVWXYZ23456789]{4}$");

    @Mock
    private BackupCodeRepository backupCodeRepository;

    @Mock
    private AuditService auditService;

    private BackupCodeService backupCodeService;

    @BeforeEach
    void setUp() {
        backupCodeService = new BackupCodeService(backupCodeRepository, auditService, TEST_STRENGTH);
    }

    @Test
    void constructorRejectsStrengthBelow4AndAbove15() {
        assertThatThrownBy(() -> new BackupCodeService(backupCodeRepository, auditService, 3))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new BackupCodeService(backupCodeRepository, auditService, 16))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @SuppressWarnings("unchecked")
    void generateForUserReturns10DistinctFormattedCodesDeletesOldSavesHashesOnlyAndAuditsWithDeviceId() {
        UUID userId = UUID.randomUUID();
        UUID deviceId = UUID.randomUUID();
        String ip = "192.0.2.10";
        when(backupCodeRepository.saveAll(any())).thenAnswer(inv -> inv.getArgument(0));

        List<String> codes = backupCodeService.generateForUser(userId, deviceId, ip);

        assertThat(codes).hasSize(10);
        assertThat(new HashSet<>(codes)).hasSize(10);
        for (String code : codes) {
            assertThat(code).matches(CODE_PATTERN);
        }

        ArgumentCaptor<List<BackupCode>> savedCaptor = ArgumentCaptor.forClass(List.class);
        InOrder order = inOrder(backupCodeRepository, auditService);
        order.verify(backupCodeRepository).deleteByUserId(userId);
        order.verify(backupCodeRepository).saveAll(savedCaptor.capture());
        order.verify(auditService).log(userId, deviceId, AuditEvent.BACKUP_CODES_GENERATED, ip, null);

        List<BackupCode> savedEntities = savedCaptor.getValue();
        assertThat(savedEntities).hasSize(10);

        Set<String> normalizedPlaintext = new HashSet<>();
        for (String code : codes) {
            normalizedPlaintext.add(BackupCodeService.normalize(code));
        }

        BCryptPasswordEncoder verifier = new BCryptPasswordEncoder(TEST_STRENGTH);
        for (int i = 0; i < savedEntities.size(); i++) {
            BackupCode entity = savedEntities.get(i);
            assertThat(entity.getId()).isNotNull();
            assertThat(entity.getUserId()).isEqualTo(userId);
            assertThat(entity.isUsed()).isFalse();
            assertThat(entity.getCodeHash()).startsWith("$2");
            assertThat(codes).doesNotContain(entity.getCodeHash());
            assertThat(normalizedPlaintext).doesNotContain(entity.getCodeHash());

            String expectedNormalized = BackupCodeService.normalize(codes.get(i));
            assertThat(verifier.matches(expectedNormalized, entity.getCodeHash())).isTrue();
        }
    }

    @Test
    void generateForUserAllowsNullDeviceId() {
        UUID userId = UUID.randomUUID();
        String ip = "192.0.2.11";
        when(backupCodeRepository.saveAll(any())).thenAnswer(inv -> inv.getArgument(0));

        backupCodeService.generateForUser(userId, null, ip);

        verify(auditService).log(userId, null, AuditEvent.BACKUP_CODES_GENERATED, ip, null);
    }

    @Test
    void consumeWithMatchingCodeAndVariedCaseAndDashesReturnsTrueMarksUsedAndAuditsWithDeviceId() {
        UUID userId = UUID.randomUUID();
        UUID deviceId = UUID.randomUUID();
        String ip = "198.51.100.20";
        String hash = new BCryptPasswordEncoder(TEST_STRENGTH).encode("ABCDEFGH2345");
        BackupCode entity = new BackupCode(userId, hash);

        when(backupCodeRepository.findByUserIdAndUsedFalse(userId)).thenReturn(List.of(entity));
        when(backupCodeRepository.markUsedIfUnused(entity.getId())).thenReturn(1);

        boolean consumed = backupCodeService.consume(userId, deviceId, "  ab cd-efgh 2345  ", ip);

        assertThat(consumed).isTrue();
        verify(backupCodeRepository).markUsedIfUnused(entity.getId());
        verify(auditService).log(userId, deviceId, AuditEvent.BACKUP_CODE_USED, ip, null);
        verify(auditService, never()).log(any(), any(), eq(AuditEvent.BACKUP_CODE_FAILED), any(), any());
    }

    @Test
    void consumeWithWrongCodeReturnsFalseAndAuditsFailedWithDeviceIdWithoutMarkingUsed() {
        UUID userId = UUID.randomUUID();
        UUID deviceId = UUID.randomUUID();
        String ip = "198.51.100.21";
        String hash = new BCryptPasswordEncoder(TEST_STRENGTH).encode("ABCDEFGH2345");
        BackupCode entity = new BackupCode(userId, hash);

        when(backupCodeRepository.findByUserIdAndUsedFalse(userId)).thenReturn(List.of(entity));

        String wrongCode = "ZZZZ-ZZZZ-9999";
        boolean consumed = backupCodeService.consume(userId, deviceId, wrongCode, ip);

        assertThat(consumed).isFalse();
        verify(backupCodeRepository, never()).markUsedIfUnused(any());

        ArgumentCaptor<String> detailsCaptor = ArgumentCaptor.forClass(String.class);
        verify(auditService).log(
                eq(userId), eq(deviceId), eq(AuditEvent.BACKUP_CODE_FAILED), eq(ip), detailsCaptor.capture());
        assertThat(detailsCaptor.getValue()).isNull();
    }

    @Test
    void consumeWithInvalidFormatOrNullDoesNotReadDatabaseAndAuditsFailedWithDeviceId() {
        UUID userId = UUID.randomUUID();
        UUID deviceId = UUID.randomUUID();
        String ip = "198.51.100.22";

        assertThat(backupCodeService.consume(userId, deviceId, null, ip)).isFalse();
        assertThat(backupCodeService.consume(userId, deviceId, "   ", ip)).isFalse();
        assertThat(backupCodeService.consume(userId, deviceId, "ABCD-EFGH-234", ip)).isFalse();
        assertThat(backupCodeService.consume(userId, deviceId, "ABCD-EFGH-23456", ip)).isFalse();
        assertThat(backupCodeService.consume(userId, deviceId, "01IL-OUAB-2345", ip)).isFalse();

        verifyNoInteractions(backupCodeRepository);

        ArgumentCaptor<String> detailsCaptor = ArgumentCaptor.forClass(String.class);
        verify(auditService, times(5)).log(
                eq(userId), eq(deviceId), eq(AuditEvent.BACKUP_CODE_FAILED), eq(ip), detailsCaptor.capture());
        assertThat(detailsCaptor.getAllValues()).containsOnlyNulls();
    }

    @Test
    void consumeWhenAtomicUpdateReturnsZeroReturnsFalseAndAuditsFailedWithDeviceId() {
        UUID userId = UUID.randomUUID();
        UUID deviceId = UUID.randomUUID();
        String ip = "198.51.100.23";
        String hash = new BCryptPasswordEncoder(TEST_STRENGTH).encode("ABCDEFGH2345");
        BackupCode entity = new BackupCode(userId, hash);

        when(backupCodeRepository.findByUserIdAndUsedFalse(userId)).thenReturn(List.of(entity));
        when(backupCodeRepository.markUsedIfUnused(entity.getId())).thenReturn(0);

        boolean consumed = backupCodeService.consume(userId, deviceId, "ABCD-EFGH-2345", ip);

        assertThat(consumed).isFalse();
        verify(backupCodeRepository).markUsedIfUnused(entity.getId());
        verify(auditService).log(userId, deviceId, AuditEvent.BACKUP_CODE_FAILED, ip, null);
        verify(auditService, never()).log(any(), any(), eq(AuditEvent.BACKUP_CODE_USED), any(), any());
    }

    @Test
    void auditNeverReceivesPlaintextOrHashAcrossGenerateAndConsume() {
        UUID userId = UUID.randomUUID();
        UUID deviceId = UUID.randomUUID();
        String ip = "192.0.2.50";
        when(backupCodeRepository.saveAll(any())).thenAnswer(inv -> inv.getArgument(0));

        List<String> generated = backupCodeService.generateForUser(userId, deviceId, ip);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<BackupCode>> savedCaptor = ArgumentCaptor.forClass(List.class);
        verify(backupCodeRepository).saveAll(savedCaptor.capture());
        BackupCode firstEntity = savedCaptor.getValue().get(0);
        String firstCode = generated.get(0);

        when(backupCodeRepository.findByUserIdAndUsedFalse(userId)).thenReturn(List.of(firstEntity));
        when(backupCodeRepository.markUsedIfUnused(firstEntity.getId())).thenReturn(1);
        assertThat(backupCodeService.consume(userId, deviceId, firstCode, ip)).isTrue();

        ArgumentCaptor<String> ipCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> detailsCaptor = ArgumentCaptor.forClass(String.class);
        verify(auditService, times(2)).log(
                eq(userId), eq(deviceId), any(), ipCaptor.capture(), detailsCaptor.capture());
        assertThat(detailsCaptor.getAllValues()).containsOnlyNulls();
        assertThat(ipCaptor.getAllValues()).containsExactly(ip, ip);
    }

    @Test
    void remainingDelegatesToRepositoryCount() {
        UUID userId = UUID.randomUUID();
        when(backupCodeRepository.countByUserIdAndUsedFalse(userId)).thenReturn(7L);

        assertThat(backupCodeService.remaining(userId)).isEqualTo(7L);
        verify(backupCodeRepository).countByUserIdAndUsedFalse(userId);
    }

    @Test
    void consumeThrows429BackupCodeLockedAt5FailuresInLast15MinutesWithoutCheckingOrConsuming() {
        UUID userId = UUID.randomUUID();
        UUID deviceId = UUID.randomUUID();
        when(auditService.countRecent(eq(userId), eq(AuditEvent.BACKUP_CODE_FAILED), any(Instant.class)))
                .thenReturn(5L);

        assertThatThrownBy(() -> backupCodeService.consume(userId, deviceId, "ABCD-EFGH-2345", "192.0.2.10"))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> {
                    ApiException api = (ApiException) ex;
                    assertThat(api.getStatus()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
                    assertThat(api.getCode()).isEqualTo("BACKUP_CODE_LOCKED");
                });

        verifyNoInteractions(backupCodeRepository);
        verify(auditService, never()).log(any(), any(), any(), any(), any());
    }

    @Test
    void consumeAllowsAttemptWhenFewerThan5FailuresInLast15Minutes() {
        UUID userId = UUID.randomUUID();
        UUID deviceId = UUID.randomUUID();
        String hash = new BCryptPasswordEncoder(TEST_STRENGTH).encode("ABCDEFGH2345");
        BackupCode entity = new BackupCode(userId, hash);

        when(auditService.countRecent(eq(userId), eq(AuditEvent.BACKUP_CODE_FAILED), any(Instant.class)))
                .thenReturn(4L);
        when(backupCodeRepository.findByUserIdAndUsedFalse(userId)).thenReturn(List.of(entity));
        when(backupCodeRepository.markUsedIfUnused(entity.getId())).thenReturn(1);

        assertThat(backupCodeService.consume(userId, deviceId, "ABCD-EFGH-2345", "192.0.2.10")).isTrue();
    }
}
