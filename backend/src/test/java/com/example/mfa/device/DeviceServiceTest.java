package com.example.mfa.device;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.example.mfa.audit.AuditEvent;
import com.example.mfa.audit.AuditService;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class DeviceServiceTest {

    @Mock
    private DeviceRepository deviceRepository;

    @Mock
    private AuditService auditService;

    @InjectMocks
    private DeviceService deviceService;

    @Test
    void registerCreatesUntrustedDeviceAndLogsAuditEvent() {
        UUID userId = UUID.randomUUID();
        UUID generatedDeviceId = UUID.randomUUID();
        when(deviceRepository.save(any(Device.class))).thenAnswer(invocation -> {
            Device device = invocation.getArgument(0);
            device.setId(generatedDeviceId);
            return device;
        });

        Device result = deviceService.register(userId, "Google", "Pixel 8", "Android 15", "192.0.2.10");

        ArgumentCaptor<Device> captor = ArgumentCaptor.forClass(Device.class);
        verify(deviceRepository).save(captor.capture());
        Device saved = captor.getValue();
        assertThat(saved.getUserId()).isEqualTo(userId);
        assertThat(saved.getBrand()).isEqualTo("Google");
        assertThat(saved.getModel()).isEqualTo("Pixel 8");
        assertThat(saved.getOsVersion()).isEqualTo("Android 15");
        assertThat(saved.getLastIp()).isEqualTo("192.0.2.10");
        assertThat(saved.isTrusted()).isFalse();
        assertThat(saved.getLastSeenAt()).isNotNull();

        assertThat(result.getId()).isEqualTo(generatedDeviceId);
        assertThat(result.isTrusted()).isFalse();

        verify(auditService).log(eq(userId), eq(generatedDeviceId), eq(AuditEvent.DEVICE_ADDED), eq("192.0.2.10"), isNull());
    }

    @Test
    void markTrustedWhenOwnedByUserMarksDeviceTrustedAndLogsAudit() {
        UUID userId = UUID.randomUUID();
        UUID deviceId = UUID.randomUUID();
        Device device = new Device(userId, "Apple", "iPhone 15", "iOS 18", "198.51.100.5");
        device.setId(deviceId);

        when(deviceRepository.findByIdAndUserId(deviceId, userId)).thenReturn(Optional.of(device));
        when(deviceRepository.save(device)).thenReturn(device);

        Device result = deviceService.markTrusted(userId, deviceId, "198.51.100.5");

        assertThat(result.isTrusted()).isTrue();
        verify(deviceRepository).save(device);
        verify(auditService).log(eq(userId), eq(deviceId), eq(AuditEvent.DEVICE_TRUSTED), eq("198.51.100.5"), isNull());
    }

    @Test
    void markTrustedThrowsSameNotFoundExceptionWhenMissingOrOwnedByAnotherUser() {
        UUID ownerId = UUID.randomUUID();
        UUID otherUserId = UUID.randomUUID();
        UUID missingDeviceId = UUID.randomUUID();
        UUID othersDeviceId = UUID.randomUUID();

        when(deviceRepository.findByIdAndUserId(missingDeviceId, ownerId)).thenReturn(Optional.empty());
        when(deviceRepository.findByIdAndUserId(othersDeviceId, otherUserId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> deviceService.markTrusted(ownerId, missingDeviceId, "198.51.100.5"))
                .isInstanceOf(DeviceNotFoundException.class)
                .hasMessage("Device not found: " + missingDeviceId);

        assertThatThrownBy(() -> deviceService.markTrusted(otherUserId, othersDeviceId, "198.51.100.5"))
                .isInstanceOf(DeviceNotFoundException.class)
                .hasMessage("Device not found: " + othersDeviceId);

        verify(deviceRepository, never()).save(any());
        verifyNoInteractions(auditService);
    }

    @Test
    void removeWhenOwnedByUserDeletesDeviceAndLogsAudit() {
        UUID userId = UUID.randomUUID();
        UUID deviceId = UUID.randomUUID();
        Device device = new Device(userId, "Samsung", "Galaxy S24", "Android 14", "203.0.113.42");
        device.setId(deviceId);

        when(deviceRepository.findByIdAndUserId(deviceId, userId)).thenReturn(Optional.of(device));

        deviceService.remove(userId, deviceId, "203.0.113.42");

        verify(deviceRepository).delete(device);
        ArgumentCaptor<String> detailsCaptor = ArgumentCaptor.forClass(String.class);
        verify(auditService).log(eq(userId), eq(deviceId), eq(AuditEvent.DEVICE_REMOVED), eq("203.0.113.42"), detailsCaptor.capture());
        assertThat(detailsCaptor.getValue())
                .isEqualTo("deviceId=" + deviceId + "; Samsung Galaxy S24")
                .contains(deviceId.toString())
                .contains("Samsung");
    }

    @Test
    void removeThrowsSameNotFoundExceptionWhenMissingOrOwnedByAnotherUser() {
        UUID userId = UUID.randomUUID();
        UUID anotherUserId = UUID.randomUUID();
        UUID missingDeviceId = UUID.randomUUID();
        UUID foreignDeviceId = UUID.randomUUID();

        when(deviceRepository.findByIdAndUserId(missingDeviceId, userId)).thenReturn(Optional.empty());
        when(deviceRepository.findByIdAndUserId(foreignDeviceId, anotherUserId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> deviceService.remove(userId, missingDeviceId, "203.0.113.42"))
                .isInstanceOf(DeviceNotFoundException.class)
                .hasMessage("Device not found: " + missingDeviceId);

        assertThatThrownBy(() -> deviceService.remove(anotherUserId, foreignDeviceId, "203.0.113.42"))
                .isInstanceOf(DeviceNotFoundException.class)
                .hasMessage("Device not found: " + foreignDeviceId);

        verify(deviceRepository, never()).delete(any());
        verifyNoInteractions(auditService);
    }

    @Test
    void isTrustedReturnsTrueOnlyForOwnedTrustedDevice() {
        UUID userId = UUID.randomUUID();
        UUID trustedDeviceId = UUID.randomUUID();
        UUID untrustedDeviceId = UUID.randomUUID();
        UUID foreignDeviceId = UUID.randomUUID();

        Device trustedDevice = new Device(userId, "Google", "Pixel 9", "Android 15", "192.0.2.1");
        trustedDevice.setId(trustedDeviceId);
        trustedDevice.setTrusted(true);

        Device untrustedDevice = new Device(userId, "Google", "Pixel 7", "Android 14", "192.0.2.2");
        untrustedDevice.setId(untrustedDeviceId);
        untrustedDevice.setTrusted(false);

        when(deviceRepository.findByIdAndUserId(trustedDeviceId, userId)).thenReturn(Optional.of(trustedDevice));
        when(deviceRepository.findByIdAndUserId(untrustedDeviceId, userId)).thenReturn(Optional.of(untrustedDevice));
        when(deviceRepository.findByIdAndUserId(foreignDeviceId, userId)).thenReturn(Optional.empty());

        assertThat(deviceService.isTrusted(userId, trustedDeviceId)).isTrue();
        assertThat(deviceService.isTrusted(userId, untrustedDeviceId)).isFalse();
        assertThat(deviceService.isTrusted(userId, foreignDeviceId)).isFalse();
    }

    @Test
    void listForUserReturnsDevicesFromRepository() {
        UUID userId = UUID.randomUUID();
        Device device = new Device(userId, "Apple", "iPhone 16", "iOS 18", "198.51.100.1");
        when(deviceRepository.findByUserIdOrderByCreatedAtDesc(userId)).thenReturn(List.of(device));

        List<Device> devices = deviceService.listForUser(userId);

        assertThat(devices).containsExactly(device);
        verify(deviceRepository).findByUserIdOrderByCreatedAtDesc(userId);
    }

    @Test
    void touchUpdatesLastIpAndLastSeenAt() {
        UUID userId = UUID.randomUUID();
        UUID deviceId = UUID.randomUUID();
        Device device = new Device(userId, "Google", "Pixel 8", "Android 15", "192.0.2.1");
        device.setId(deviceId);
        Instant previousSeenAt = Instant.now().minusSeconds(3600);
        device.setLastSeenAt(previousSeenAt);

        when(deviceRepository.findById(deviceId)).thenReturn(Optional.of(device));
        when(deviceRepository.save(device)).thenReturn(device);

        Device updated = deviceService.touch(deviceId, "203.0.113.99");

        assertThat(updated.getLastIp()).isEqualTo("203.0.113.99");
        assertThat(updated.getLastSeenAt()).isAfter(previousSeenAt);
        verify(deviceRepository).save(device);
        verifyNoInteractions(auditService);
    }

    @Test
    void touchWhenMissingThrowsDeviceNotFoundException() {
        UUID missingDeviceId = UUID.randomUUID();
        when(deviceRepository.findById(missingDeviceId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> deviceService.touch(missingDeviceId, "203.0.113.99"))
                .isInstanceOf(DeviceNotFoundException.class)
                .hasMessage("Device not found: " + missingDeviceId);
    }
}
