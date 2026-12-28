package com.example.mfa.device;

import com.example.mfa.audit.AuditEvent;
import com.example.mfa.audit.AuditService;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DeviceService {

    private final DeviceRepository deviceRepository;
    private final AuditService auditService;

    public DeviceService(DeviceRepository deviceRepository, AuditService auditService) {
        this.deviceRepository = deviceRepository;
        this.auditService = auditService;
    }

    @Transactional
    public Device register(UUID userId, String brand, String model, String osVersion, String ip) {
        Objects.requireNonNull(userId, "userId must not be null");
        Device device = new Device(userId, brand, model, osVersion, ip);
        device.setTrusted(false);
        device.setLastSeenAt(Instant.now());
        Device saved = deviceRepository.save(device);
        auditService.log(userId, saved.getId(), AuditEvent.DEVICE_ADDED, ip, null);
        return saved;
    }

    @Transactional
    public Device markTrusted(UUID userId, UUID deviceId, String ip) {
        Objects.requireNonNull(userId, "userId must not be null");
        Objects.requireNonNull(deviceId, "deviceId must not be null");
        Device device = deviceRepository.findByIdAndUserId(deviceId, userId)
                .orElseThrow(() -> new DeviceNotFoundException(deviceId));
        device.setTrusted(true);
        Device saved = deviceRepository.save(device);
        auditService.log(userId, saved.getId(), AuditEvent.DEVICE_TRUSTED, ip, null);
        return saved;
    }

    @Transactional(readOnly = true)
    public boolean isTrusted(UUID userId, UUID deviceId) {
        Objects.requireNonNull(userId, "userId must not be null");
        Objects.requireNonNull(deviceId, "deviceId must not be null");
        return deviceRepository.findByIdAndUserId(deviceId, userId)
                .map(Device::isTrusted)
                .orElse(false);
    }

    @Transactional(readOnly = true)
    public List<Device> listForUser(UUID userId) {
        Objects.requireNonNull(userId, "userId must not be null");
        return deviceRepository.findByUserIdOrderByCreatedAtDesc(userId);
    }

    @Transactional
    public Device touch(UUID deviceId, String ip) {
        Objects.requireNonNull(deviceId, "deviceId must not be null");
        Device device = deviceRepository.findById(deviceId)
                .orElseThrow(() -> new DeviceNotFoundException(deviceId));
        device.setLastIp(ip);
        device.setLastSeenAt(Instant.now());
        return deviceRepository.save(device);
    }

    @Transactional
    public void remove(UUID userId, UUID deviceId, String ip) {
        Objects.requireNonNull(userId, "userId must not be null");
        Objects.requireNonNull(deviceId, "deviceId must not be null");
        Device device = deviceRepository.findByIdAndUserId(deviceId, userId)
                .orElseThrow(() -> new DeviceNotFoundException(deviceId));
        UUID removedDeviceId = device.getId();
        String brand = Objects.toString(device.getBrand(), "");
        String model = Objects.toString(device.getModel(), "");
        String label = (brand + " " + model).trim();
        String details = label.isEmpty()
                ? "deviceId=" + removedDeviceId
                : "deviceId=" + removedDeviceId + "; " + label;
        deviceRepository.delete(device);
        auditService.log(userId, removedDeviceId, AuditEvent.DEVICE_REMOVED, ip, details);
    }
}
