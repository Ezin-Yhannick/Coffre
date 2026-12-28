package com.example.mfa.device;

import java.time.Instant;
import java.util.UUID;

public record DeviceResponse(
        UUID id,
        String brand,
        String model,
        String osVersion,
        String lastIp,
        boolean trusted,
        boolean current,
        Instant lastSeenAt,
        Instant createdAt) {

    public static DeviceResponse from(Device device, UUID currentDeviceId) {
        UUID id = device.getId();
        boolean current = id != null && id.equals(currentDeviceId);
        return new DeviceResponse(
                id,
                device.getBrand(),
                device.getModel(),
                device.getOsVersion(),
                device.getLastIp(),
                device.isTrusted(),
                current,
                device.getLastSeenAt(),
                device.getCreatedAt());
    }
}
