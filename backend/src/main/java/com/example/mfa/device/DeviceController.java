package com.example.mfa.device;

import com.example.mfa.qr.CallerIdentity;
import com.example.mfa.qr.CallerIdentityResolver;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/me/devices")
public class DeviceController {

    private final CallerIdentityResolver callerIdentityResolver;
    private final DeviceService deviceService;

    public DeviceController(
            CallerIdentityResolver callerIdentityResolver,
            DeviceService deviceService) {
        this.callerIdentityResolver = Objects.requireNonNull(
                callerIdentityResolver, "callerIdentityResolver must not be null");
        this.deviceService = Objects.requireNonNull(
                deviceService, "deviceService must not be null");
    }

    @GetMapping
    public List<DeviceResponse> list(HttpServletRequest request) {
        CallerIdentity caller = callerIdentityResolver.resolveAccessToken(request);
        return deviceService.listForUser(caller.userId()).stream()
                .map(device -> DeviceResponse.from(device, caller.deviceId()))
                .toList();
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id, HttpServletRequest request) {
        CallerIdentity caller = callerIdentityResolver.resolveAccessToken(request);
        deviceService.remove(caller.userId(), id, request.getRemoteAddr());
    }
}
