package com.example.mfa.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

@ExtendWith(MockitoExtension.class)
class AuditServiceTest {

    @Mock
    private AuditLogRepository auditLogRepository;

    @InjectMocks
    private AuditService auditService;

    @Test
    void logSavesAuditLogEntry() {
        UUID userId = UUID.randomUUID();
        UUID deviceId = UUID.randomUUID();

        auditService.log(userId, deviceId, AuditEvent.LOGIN_OK, "192.0.2.5", "method=password");

        ArgumentCaptor<AuditLog> captor = ArgumentCaptor.forClass(AuditLog.class);
        verify(auditLogRepository).save(captor.capture());
        AuditLog saved = captor.getValue();
        assertThat(saved.getUserId()).isEqualTo(userId);
        assertThat(saved.getDeviceId()).isEqualTo(deviceId);
        assertThat(saved.getEvent()).isEqualTo(AuditEvent.LOGIN_OK);
        assertThat(saved.getIp()).isEqualTo("192.0.2.5");
        assertThat(saved.getDetails()).isEqualTo("method=password");
    }

    @Test
    void listForUserWithoutEventFilterDelegatesToRepository() {
        UUID userId = UUID.randomUUID();
        Pageable pageable = PageRequest.of(0, 20);
        AuditLog entry = new AuditLog(userId, null, AuditEvent.PASSWORD_CHANGED, "192.0.2.5", null);
        Page<AuditLog> expected = new PageImpl<>(List.of(entry), pageable, 1);

        when(auditLogRepository.findForUser(userId, null, pageable)).thenReturn(expected);

        Page<AuditLog> result = auditService.listForUser(userId, null, pageable);

        assertThat(result).isSameAs(expected);
        verify(auditLogRepository).findForUser(userId, null, pageable);
    }

    @Test
    void listForUserWithEventFilterDelegatesToRepository() {
        UUID userId = UUID.randomUUID();
        Pageable pageable = PageRequest.of(0, 10);
        AuditLog entry = new AuditLog(userId, null, AuditEvent.OTP_FAIL, "192.0.2.5", null);
        Page<AuditLog> expected = new PageImpl<>(List.of(entry), pageable, 1);

        when(auditLogRepository.findForUser(userId, AuditEvent.OTP_FAIL, pageable)).thenReturn(expected);

        Page<AuditLog> result = auditService.listForUser(userId, AuditEvent.OTP_FAIL, pageable);

        assertThat(result).isSameAs(expected);
        verify(auditLogRepository).findForUser(userId, AuditEvent.OTP_FAIL, pageable);
    }

    @Test
    void listAllWithoutFiltersCallsFindAllByOrderByCreatedAtDesc() {
        Pageable pageable = PageRequest.of(0, 20);
        AuditLog entry = new AuditLog(UUID.randomUUID(), null, AuditEvent.LOGIN_OK, "192.0.2.1", null);
        Page<AuditLog> expected = new PageImpl<>(List.of(entry), pageable, 1);

        when(auditLogRepository.findAllByOrderByCreatedAtDesc(pageable)).thenReturn(expected);

        Page<AuditLog> result = auditService.listAll(null, null, pageable);

        assertThat(result).isSameAs(expected);
        verify(auditLogRepository).findAllByOrderByCreatedAtDesc(pageable);
        org.mockito.Mockito.verifyNoMoreInteractions(auditLogRepository);
    }

    @Test
    void listAllWithUserIdOnlyCallsFindByUserIdOrderByCreatedAtDesc() {
        UUID userId = UUID.randomUUID();
        Pageable pageable = PageRequest.of(0, 20);
        AuditLog entry = new AuditLog(userId, null, AuditEvent.LOGIN_OK, "192.0.2.1", null);
        Page<AuditLog> expected = new PageImpl<>(List.of(entry), pageable, 1);

        when(auditLogRepository.findByUserIdOrderByCreatedAtDesc(userId, pageable)).thenReturn(expected);

        Page<AuditLog> result = auditService.listAll(userId, null, pageable);

        assertThat(result).isSameAs(expected);
        verify(auditLogRepository).findByUserIdOrderByCreatedAtDesc(userId, pageable);
        org.mockito.Mockito.verifyNoMoreInteractions(auditLogRepository);
    }

    @Test
    void listAllWithEventOnlyCallsFindByEventOrderByCreatedAtDesc() {
        Pageable pageable = PageRequest.of(0, 20);
        AuditLog entry = new AuditLog(UUID.randomUUID(), null, AuditEvent.QR_DENIED, "192.0.2.1", null);
        Page<AuditLog> expected = new PageImpl<>(List.of(entry), pageable, 1);

        when(auditLogRepository.findByEventOrderByCreatedAtDesc(AuditEvent.QR_DENIED, pageable)).thenReturn(expected);

        Page<AuditLog> result = auditService.listAll(null, AuditEvent.QR_DENIED, pageable);

        assertThat(result).isSameAs(expected);
        verify(auditLogRepository).findByEventOrderByCreatedAtDesc(AuditEvent.QR_DENIED, pageable);
        org.mockito.Mockito.verifyNoMoreInteractions(auditLogRepository);
    }

    @Test
    void listAllWithUserIdAndEventCallsFindByUserIdAndEventOrderByCreatedAtDesc() {
        UUID userId = UUID.randomUUID();
        Pageable pageable = PageRequest.of(0, 20);
        AuditLog entry = new AuditLog(userId, null, AuditEvent.DEVICE_TRUSTED, "192.0.2.1", null);
        Page<AuditLog> expected = new PageImpl<>(List.of(entry), pageable, 1);

        when(auditLogRepository.findByUserIdAndEventOrderByCreatedAtDesc(userId, AuditEvent.DEVICE_TRUSTED, pageable))
                .thenReturn(expected);

        Page<AuditLog> result = auditService.listAll(userId, AuditEvent.DEVICE_TRUSTED, pageable);

        assertThat(result).isSameAs(expected);
        verify(auditLogRepository).findByUserIdAndEventOrderByCreatedAtDesc(userId, AuditEvent.DEVICE_TRUSTED, pageable);
        org.mockito.Mockito.verifyNoMoreInteractions(auditLogRepository);
    }

    @Test
    void countRecentDelegatesToRepository() {
        UUID userId = UUID.randomUUID();
        Instant since = Instant.parse("2026-12-28T10:00:00Z");
        when(auditLogRepository.countByUserIdAndEventAndCreatedAtAfter(
                userId, AuditEvent.BACKUP_CODE_FAILED, since)).thenReturn(5L);

        long count = auditService.countRecent(userId, AuditEvent.BACKUP_CODE_FAILED, since);

        assertThat(count).isEqualTo(5L);
        verify(auditLogRepository).countByUserIdAndEventAndCreatedAtAfter(
                userId, AuditEvent.BACKUP_CODE_FAILED, since);
    }
}
