package com.example.mfa.device;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.mfa.common.GlobalExceptionHandler;
import com.example.mfa.qr.CallerIdentity;
import com.example.mfa.qr.CallerIdentityResolver;
import com.example.mfa.qr.UnauthenticatedCallerException;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

@ExtendWith(MockitoExtension.class)
class DeviceControllerTest {

    @Mock
    private CallerIdentityResolver callerIdentityResolver;

    @Mock
    private DeviceService deviceService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        DeviceController controller = new DeviceController(callerIdentityResolver, deviceService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void listReturnsDevicesWithCurrentFlagAndExcludesUserId() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID currentDeviceId = UUID.randomUUID();
        UUID otherDeviceId = UUID.randomUUID();
        Instant now = Instant.parse("2026-11-29T12:00:00Z");

        Device currentDevice = new Device(userId, "Google", "Pixel 8", "Android 15", "192.0.2.10");
        currentDevice.setId(currentDeviceId);
        currentDevice.setTrusted(true);
        currentDevice.setLastSeenAt(now);
        currentDevice.setCreatedAt(now.minusSeconds(3600));

        Device otherDevice = new Device(userId, "Apple", "iPhone 15", "iOS 18", "198.51.100.2");
        otherDevice.setId(otherDeviceId);
        otherDevice.setTrusted(false);
        otherDevice.setLastSeenAt(now.minusSeconds(120));
        otherDevice.setCreatedAt(now.minusSeconds(7200));

        when(callerIdentityResolver.resolveAccessToken(any())).thenReturn(new CallerIdentity(userId, currentDeviceId));
        when(deviceService.listForUser(userId)).thenReturn(List.of(currentDevice, otherDevice));

        MvcResult result = mockMvc.perform(get("/api/me/devices"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(currentDeviceId.toString()))
                .andExpect(jsonPath("$[0].brand").value("Google"))
                .andExpect(jsonPath("$[0].model").value("Pixel 8"))
                .andExpect(jsonPath("$[0].osVersion").value("Android 15"))
                .andExpect(jsonPath("$[0].lastIp").value("192.0.2.10"))
                .andExpect(jsonPath("$[0].trusted").value(true))
                .andExpect(jsonPath("$[0].current").value(true))
                .andExpect(jsonPath("$[0].lastSeenAt").exists())
                .andExpect(jsonPath("$[0].createdAt").exists())
                .andExpect(jsonPath("$[0].userId").doesNotExist())
                .andExpect(jsonPath("$[1].id").value(otherDeviceId.toString()))
                .andExpect(jsonPath("$[1].current").value(false))
                .andExpect(jsonPath("$[1].trusted").value(false))
                .andExpect(jsonPath("$[1].userId").doesNotExist())
                .andReturn();

        String body = result.getResponse().getContentAsString();
        assertThat(body).doesNotContain("userId");
        assertThat(body).doesNotContain(userId.toString());

        verify(callerIdentityResolver).resolveAccessToken(any());
        verify(callerIdentityResolver, never()).resolveStepToken(any());
        verify(deviceService).listForUser(userId);
    }

    @Test
    void deleteReturns204AndCallsRemoveWithUserIdDeviceIdAndRemoteAddr() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID callerDeviceId = UUID.randomUUID();
        UUID targetDeviceId = UUID.randomUUID();

        when(callerIdentityResolver.resolveAccessToken(any())).thenReturn(new CallerIdentity(userId, callerDeviceId));

        mockMvc.perform(delete("/api/me/devices/{id}", targetDeviceId)
                .header("X-Forwarded-For", "203.0.113.99")
                .with(request -> {
                    request.setRemoteAddr("198.51.100.42");
                    return request;
                }))
                .andExpect(status().isNoContent());

        verify(callerIdentityResolver).resolveAccessToken(any());
        verify(callerIdentityResolver, never()).resolveStepToken(any());
        verify(deviceService).remove(userId, targetDeviceId, "198.51.100.42");
    }

    @Test
    void deleteAllowsRemovingCurrentDeviceAndReturns204() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID currentDeviceId = UUID.randomUUID();

        when(callerIdentityResolver.resolveAccessToken(any())).thenReturn(new CallerIdentity(userId, currentDeviceId));

        mockMvc.perform(delete("/api/me/devices/{id}", currentDeviceId)
                .with(request -> {
                    request.setRemoteAddr("192.0.2.15");
                    return request;
                }))
                .andExpect(status().isNoContent());

        verify(callerIdentityResolver).resolveAccessToken(any());
        verify(callerIdentityResolver, never()).resolveStepToken(any());
        verify(deviceService).remove(userId, currentDeviceId, "192.0.2.15");
    }

    @Test
    void deleteWhenDeviceNotFoundReturns404() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID callerDeviceId = UUID.randomUUID();
        UUID missingDeviceId = UUID.randomUUID();

        when(callerIdentityResolver.resolveAccessToken(any())).thenReturn(new CallerIdentity(userId, callerDeviceId));
        doThrow(new DeviceNotFoundException(missingDeviceId))
                .when(deviceService)
                .remove(userId, missingDeviceId, "192.0.2.10");

        mockMvc.perform(delete("/api/me/devices/{id}", missingDeviceId)
                .with(request -> {
                    request.setRemoteAddr("192.0.2.10");
                    return request;
                }))
                .andExpect(status().isNotFound());

        verify(callerIdentityResolver).resolveAccessToken(any());
        verify(callerIdentityResolver, never()).resolveStepToken(any());
    }

    @Test
    void listAndDeleteWhenUnauthenticatedReturn401AndNeverCallResolveStepToken() throws Exception {
        when(callerIdentityResolver.resolveAccessToken(any()))
                .thenThrow(new UnauthenticatedCallerException("Missing token"));

        mockMvc.perform(get("/api/me/devices"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(delete("/api/me/devices/{id}", UUID.randomUUID()))
                .andExpect(status().isUnauthorized());

        verify(callerIdentityResolver, times(2)).resolveAccessToken(any());
        verify(callerIdentityResolver, never()).resolveStepToken(any());
        verifyNoInteractions(deviceService);
    }

    @Test
    void deleteWhenDeviceNotFoundReturnsJsonCode() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID callerDeviceId = UUID.randomUUID();
        UUID missingDeviceId = UUID.randomUUID();

        when(callerIdentityResolver.resolveAccessToken(any())).thenReturn(new CallerIdentity(userId, callerDeviceId));
        doThrow(new DeviceNotFoundException(missingDeviceId))
                .when(deviceService)
                .remove(userId, missingDeviceId, "192.0.2.10");

        mockMvc.perform(delete("/api/me/devices/{id}", missingDeviceId)
                .with(request -> {
                    request.setRemoteAddr("192.0.2.10");
                    return request;
                }))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("DEVICE_NOT_FOUND"));
    }
}
