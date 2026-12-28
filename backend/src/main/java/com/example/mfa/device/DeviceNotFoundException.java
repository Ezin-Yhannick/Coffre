package com.example.mfa.device;

import com.example.mfa.common.ApiException;
import java.util.UUID;
import org.springframework.http.HttpStatus;

public class DeviceNotFoundException extends ApiException {

    public DeviceNotFoundException(UUID deviceId) {
        super(HttpStatus.NOT_FOUND, "DEVICE_NOT_FOUND", "Device not found: " + deviceId);
    }
}
