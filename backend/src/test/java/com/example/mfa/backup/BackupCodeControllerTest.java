package com.example.mfa.backup;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.mfa.common.ApiException;
import com.example.mfa.common.GlobalExceptionHandler;
import com.example.mfa.device.Device;
import com.example.mfa.device.DeviceService;
import com.example.mfa.qr.CallerIdentity;
import com.example.mfa.qr.CallerIdentityResolver;
import com.example.mfa.qr.QrTokenIssuer;
import com.example.mfa.qr.TokenPair;
import com.example.mfa.qr.UnauthenticatedCallerException;
import com.example.mfa.user.User;
import com.example.mfa.user.UserRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

@ExtendWith(MockitoExtension.class)
class BackupCodeControllerTest {

    @Mock
    private CallerIdentityResolver callerIdentityResolver;

    @Mock
    private BackupCodeService backupCodeService;

    @Mock
    private QrTokenIssuer tokenIssuer;

    @Mock
    private DeviceService deviceService;

    @Mock
    private UserRepository userRepository;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        BackupCodeController controller = new BackupCodeController(
                callerIdentityResolver, backupCodeService, tokenIssuer, deviceService, userRepository);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void verifySuccessReturns200WithTokensNoStoreCacheControlPassesDeviceIdAndUsesRemoteAddrAndStepTokenOnly()
            throws Exception {
        UUID userId = UUID.randomUUID();
        UUID deviceId = UUID.randomUUID();
        when(callerIdentityResolver.resolveStepToken(any())).thenReturn(new CallerIdentity(userId, deviceId));
        when(userRepository.findById(userId)).thenReturn(Optional.of(unlockedUser(userId)));
        when(deviceService.listForUser(userId)).thenReturn(List.of(ownedDevice(userId, deviceId)));
        when(backupCodeService.consume(userId, deviceId, "ABCD-EFGH-2345", "192.0.2.10")).thenReturn(true);
        when(tokenIssuer.issueFor(userId, deviceId)).thenReturn(new TokenPair("access-jwt", "refresh-jwt"));

        mockMvc.perform(post("/api/auth/backup-code/verify")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"code\":\"ABCD-EFGH-2345\"}")
                .header("X-Forwarded-For", "203.0.113.99")
                .with(request -> {
                    request.setRemoteAddr("192.0.2.10");
                    return request;
                }))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.accessToken").value("access-jwt"))
                .andExpect(jsonPath("$.refreshToken").value("refresh-jwt"));

        verify(callerIdentityResolver).resolveStepToken(any());
        verify(callerIdentityResolver, never()).resolveAccessToken(any());
        verify(deviceService).listForUser(userId);
        verify(backupCodeService).consume(userId, deviceId, "ABCD-EFGH-2345", "192.0.2.10");
        verify(tokenIssuer).issueFor(userId, deviceId);
    }

    @Test
    void verifyWhenDeviceDoesNotBelongToUserReturns401AndNeverCallsConsume() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID foreignDeviceId = UUID.randomUUID();
        UUID otherOwnedDeviceId = UUID.randomUUID();
        when(callerIdentityResolver.resolveStepToken(any()))
                .thenReturn(new CallerIdentity(userId, foreignDeviceId));
        when(userRepository.findById(userId)).thenReturn(Optional.of(unlockedUser(userId)));
        when(deviceService.listForUser(userId))
                .thenReturn(List.of(ownedDevice(userId, otherOwnedDeviceId)));

        MvcResult foreignResult = mockMvc.perform(post("/api/auth/backup-code/verify")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"code\":\"ABCD-EFGH-2345\"}")
                .with(request -> {
                    request.setRemoteAddr("192.0.2.10");
                    return request;
                }))
                .andExpect(status().isUnauthorized())
                .andReturn();

        verify(deviceService).listForUser(userId);
        verifyNoInteractions(backupCodeService, tokenIssuer);
        assertThat(foreignResult.getResolvedException())
                .isInstanceOf(InvalidBackupCodeException.class)
                .hasMessage("Invalid backup code");
    }

    @Test
    void verifyInvalidCodeReturns401WithSameMessageAndDoesNotIssueTokens() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID deviceId = UUID.randomUUID();
        when(callerIdentityResolver.resolveStepToken(any())).thenReturn(new CallerIdentity(userId, deviceId));
        when(userRepository.findById(userId)).thenReturn(Optional.of(unlockedUser(userId)));
        when(deviceService.listForUser(userId)).thenReturn(List.of(ownedDevice(userId, deviceId)));
        when(backupCodeService.consume(userId, deviceId, "WRONG-CODE-0000", "192.0.2.10")).thenReturn(false);

        MvcResult result = mockMvc.perform(post("/api/auth/backup-code/verify")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"code\":\"WRONG-CODE-0000\"}")
                .with(request -> {
                    request.setRemoteAddr("192.0.2.10");
                    return request;
                }))
                .andExpect(status().isUnauthorized())
                .andReturn();

        assertThat(result.getResolvedException())
                .isInstanceOf(InvalidBackupCodeException.class)
                .hasMessage("Invalid backup code");
        verify(callerIdentityResolver).resolveStepToken(any());
        verify(callerIdentityResolver, never()).resolveAccessToken(any());
        verifyNoInteractions(tokenIssuer);
    }

    @Test
    void verifyWithBlankOrEmptyBodyReturns400() throws Exception {
        mockMvc.perform(post("/api/auth/backup-code/verify")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"code\":\"   \"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/auth/backup-code/verify")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/auth/backup-code/verify")
                .contentType(MediaType.APPLICATION_JSON)
                .content(""))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(callerIdentityResolver, deviceService, backupCodeService, tokenIssuer);
    }

    @Test
    void verifyWhenUnauthenticatedReturns401() throws Exception {
        when(callerIdentityResolver.resolveStepToken(any()))
                .thenThrow(new UnauthenticatedCallerException("Missing step token"));

        mockMvc.perform(post("/api/auth/backup-code/verify")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"code\":\"ABCD-EFGH-2345\"}"))
                .andExpect(status().isUnauthorized());

        verify(callerIdentityResolver, never()).resolveAccessToken(any());
        verifyNoInteractions(deviceService, backupCodeService, tokenIssuer);
    }

    @Test
    void remainingCallsResolveAccessTokenOnlyWithoutRequiringTrustedDeviceAndReturnsCount() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID untrustedDeviceId = UUID.randomUUID();
        when(callerIdentityResolver.resolveAccessToken(any()))
                .thenReturn(new CallerIdentity(userId, untrustedDeviceId));
        when(backupCodeService.remaining(userId)).thenReturn(8L);

        mockMvc.perform(get("/api/me/backup-codes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.remaining").value(8));

        verify(callerIdentityResolver).resolveAccessToken(any());
        verify(callerIdentityResolver, never()).resolveStepToken(any());
        verify(backupCodeService).remaining(userId);
        verifyNoInteractions(deviceService);
    }

    @Test
    void remainingWhenUnauthenticatedReturns401() throws Exception {
        when(callerIdentityResolver.resolveAccessToken(any()))
                .thenThrow(new UnauthenticatedCallerException("Missing access token"));

        mockMvc.perform(get("/api/me/backup-codes"))
                .andExpect(status().isUnauthorized());

        verify(callerIdentityResolver, never()).resolveStepToken(any());
        verifyNoInteractions(deviceService, backupCodeService);
    }

    @Test
    void regenerateFromUntrustedDeviceReturns403AndNeverCallsGenerateForUser() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID deviceId = UUID.randomUUID();
        when(callerIdentityResolver.resolveAccessToken(any())).thenReturn(new CallerIdentity(userId, deviceId));
        when(deviceService.isTrusted(userId, deviceId)).thenReturn(false);

        mockMvc.perform(post("/api/me/backup-codes/regenerate")
                .with(request -> {
                    request.setRemoteAddr("198.51.100.42");
                    return request;
                }))
                .andExpect(status().isForbidden());

        verify(callerIdentityResolver).resolveAccessToken(any());
        verify(callerIdentityResolver, never()).resolveStepToken(any());
        verify(deviceService).isTrusted(userId, deviceId);
        verifyNoInteractions(backupCodeService);
    }

    @Test
    void regenerateFromTrustedDeviceCallsResolveAccessTokenOnlyUsesRemoteAddrAndReturnsCodesWithNoStore()
            throws Exception {
        UUID userId = UUID.randomUUID();
        UUID deviceId = UUID.randomUUID();
        List<String> generated = List.of("AAAA-BBBB-2222", "CCCC-DDDD-3333");
        when(callerIdentityResolver.resolveAccessToken(any())).thenReturn(new CallerIdentity(userId, deviceId));
        when(deviceService.isTrusted(userId, deviceId)).thenReturn(true);
        when(backupCodeService.generateForUser(userId, deviceId, "198.51.100.42")).thenReturn(generated);

        mockMvc.perform(post("/api/me/backup-codes/regenerate")
                .header("X-Forwarded-For", "203.0.113.99")
                .with(request -> {
                    request.setRemoteAddr("198.51.100.42");
                    return request;
                }))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.codes.length()").value(2))
                .andExpect(jsonPath("$.codes[0]").value("AAAA-BBBB-2222"))
                .andExpect(jsonPath("$.codes[1]").value("CCCC-DDDD-3333"));

        verify(callerIdentityResolver).resolveAccessToken(any());
        verify(callerIdentityResolver, never()).resolveStepToken(any());
        verify(deviceService).isTrusted(userId, deviceId);
        verify(backupCodeService).generateForUser(userId, deviceId, "198.51.100.42");
    }

    @Test
    void regenerateWhenUnauthenticatedReturns401() throws Exception {
        when(callerIdentityResolver.resolveAccessToken(any()))
                .thenThrow(new UnauthenticatedCallerException("Missing access token"));

        mockMvc.perform(post("/api/me/backup-codes/regenerate"))
                .andExpect(status().isUnauthorized());

        verify(callerIdentityResolver, never()).resolveStepToken(any());
        verifyNoInteractions(deviceService, backupCodeService);
    }

    @Test
    void verifyInvalidCodeReturnsJsonCode() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID deviceId = UUID.randomUUID();
        when(callerIdentityResolver.resolveStepToken(any())).thenReturn(new CallerIdentity(userId, deviceId));
        when(userRepository.findById(userId)).thenReturn(Optional.of(unlockedUser(userId)));
        when(deviceService.listForUser(userId)).thenReturn(List.of(ownedDevice(userId, deviceId)));
        when(backupCodeService.consume(userId, deviceId, "WRONG-CODE-0000", "192.0.2.10")).thenReturn(false);

        mockMvc.perform(post("/api/auth/backup-code/verify")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"code\":\"WRONG-CODE-0000\"}")
                .with(request -> {
                    request.setRemoteAddr("192.0.2.10");
                    return request;
                }))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_BACKUP_CODE"));
    }

    @Test
    void verifyWhenAccountIsLockedReturns423BeforeConsumingCode() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID deviceId = UUID.randomUUID();
        User lockedUser = unlockedUser(userId);
        lockedUser.setLockedUntil(Instant.now().plusSeconds(300));
        when(callerIdentityResolver.resolveStepToken(any())).thenReturn(new CallerIdentity(userId, deviceId));
        when(userRepository.findById(userId)).thenReturn(Optional.of(lockedUser));

        mockMvc.perform(post("/api/auth/backup-code/verify")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"code\":\"ABCD-EFGH-2345\"}")
                .with(request -> {
                    request.setRemoteAddr("192.0.2.10");
                    return request;
                }))
                .andExpect(status().isLocked())
                .andExpect(jsonPath("$.code").value("ACCOUNT_LOCKED"));

        verifyNoInteractions(backupCodeService, tokenIssuer);
    }

    @Test
    void verifyWhenBackupCodeLockedReturns429AndDoesNotIssueTokens() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID deviceId = UUID.randomUUID();
        when(callerIdentityResolver.resolveStepToken(any())).thenReturn(new CallerIdentity(userId, deviceId));
        when(userRepository.findById(userId)).thenReturn(Optional.of(unlockedUser(userId)));
        when(deviceService.listForUser(userId)).thenReturn(List.of(ownedDevice(userId, deviceId)));
        when(backupCodeService.consume(userId, deviceId, "ABCD-EFGH-2345", "192.0.2.10"))
                .thenThrow(new ApiException(HttpStatus.TOO_MANY_REQUESTS, "BACKUP_CODE_LOCKED",
                        "Trop de tentatives. Réessayez plus tard."));

        mockMvc.perform(post("/api/auth/backup-code/verify")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"code\":\"ABCD-EFGH-2345\"}")
                .with(request -> {
                    request.setRemoteAddr("192.0.2.10");
                    return request;
                }))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("BACKUP_CODE_LOCKED"));

        verifyNoInteractions(tokenIssuer);
    }

    @Test
    void regenerateFromUntrustedDeviceReturnsJsonCode() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID deviceId = UUID.randomUUID();
        when(callerIdentityResolver.resolveAccessToken(any())).thenReturn(new CallerIdentity(userId, deviceId));
        when(deviceService.isTrusted(userId, deviceId)).thenReturn(false);

        mockMvc.perform(post("/api/me/backup-codes/regenerate"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("UNTRUSTED_DEVICE"));
    }

    private static User unlockedUser(UUID userId) {
        User user = new User("a@b.com", "Koffi", "Adjovi", "hash");
        ReflectionTestUtils.setField(user, "id", userId);
        return user;
    }

    private static Device ownedDevice(UUID userId, UUID deviceId) {
        Device device = new Device(userId, "Google", "Pixel 8", "Android 15", "192.0.2.10");
        device.setId(deviceId);
        return device;
    }
}
