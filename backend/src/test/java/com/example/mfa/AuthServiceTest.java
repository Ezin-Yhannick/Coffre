package com.example.mfa;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import com.example.mfa.audit.AuditEvent;
import com.example.mfa.audit.AuditService;
import com.example.mfa.auth.*;
import com.example.mfa.backup.BackupCodeService;
import com.example.mfa.common.ApiException;
import com.example.mfa.device.Device;
import com.example.mfa.device.DeviceService;
import com.example.mfa.user.User;
import com.example.mfa.user.UserRepository;
import com.example.mfa.user.UserStatus;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.annotation.Transactional;

class AuthServiceTest {

    private static final DeviceInfo DEVICE = new DeviceInfo("Google", "Pixel 8", "Android 15");
    private static final String IP = "192.0.2.10";

    private final PasswordEncoder encoder = Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8();
    private final JwtService jwt = new JwtService("test-secret-test-secret-test-secret-123", 15);
    private UserRepository users;
    private OtpService otp;
    private DeviceService deviceService;
    private SessionService sessions;
    private BackupCodeService backupCodeService;
    private AuditService auditService;
    private AuthService service;

    @BeforeEach
    void setUp() {
        users = mock(UserRepository.class);
        when(users.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            if (u.getId() == null) {
                ReflectionTestUtils.setField(u, "id", UUID.randomUUID());
            }
            return u;
        });
        otp = mock(OtpService.class);
        deviceService = mock(DeviceService.class);
        sessions = mock(SessionService.class);
        backupCodeService = mock(BackupCodeService.class);
        auditService = mock(AuditService.class);
        service = new AuthService(
                users, encoder, jwt, otp, deviceService, sessions, backupCodeService, auditService);
    }

    @Test
    void registerRejectsWeakPassword() {
        ApiException e = assertThrows(ApiException.class,
            () -> service.register(new RegisterRequest("a@b.com", "faible", "Koffi", "Adjovi", DEVICE, null), IP));
        assertEquals("WEAK_PASSWORD", e.getCode());
        verifyNoInteractions(deviceService, otp);
    }

    @Test
    void registerRejectsExistingEmail() {
        when(users.existsByEmailIgnoreCase("a@b.com")).thenReturn(true);
        ApiException e = assertThrows(ApiException.class,
            () -> service.register(new RegisterRequest(
                    "a@b.com", "MotDePasse2026!", "Koffi", "Adjovi", DEVICE, null), IP));
        assertEquals(HttpStatus.CONFLICT, e.getStatus());
        verifyNoInteractions(deviceService, otp);
    }

    @Test
    void registerHashesPasswordResolvesNewDeviceAfterOtpAndReturnsOtpStepWithDid() {
        UUID deviceId = UUID.randomUUID();
        when(deviceService.register(any(), eq("Google"), eq("Pixel 8"), eq("Android 15"), eq(IP)))
                .thenAnswer(inv -> device(inv.getArgument(0), deviceId, false));

        StepResponse res = service.register(
                new RegisterRequest("A@B.com", "MotDePasse2026!", "Koffi", "Adjovi", DEVICE, null), IP);

        assertEquals(Step.OTP, res.nextStep());
        assertEquals(deviceId, res.deviceId());
        assertNull(res.accessToken());
        assertNull(res.refreshToken());
        assertNull(res.backupCodes());
        assertEquals(deviceId, JwtService.deviceIdOf(jwt.parse(res.stepToken())));

        InOrder order = inOrder(users, otp, deviceService);
        order.verify(users).save(argThat(u -> u.getEmail().equals("a@b.com")
                && !u.getPasswordHash().contains("MotDePasse2026!")
                && encoder.matches("MotDePasse2026!", u.getPasswordHash())));
        order.verify(otp).sendCode(any(User.class));
        order.verify(deviceService).register(any(), eq("Google"), eq("Pixel 8"), eq("Android 15"), eq(IP));
    }

    @Test
    void loginWithUnknownEmailGivesGenericErrorAndAuditsLoginFailWithNullUserId() {
        when(users.findByEmailIgnoreCase("x@y.com")).thenReturn(Optional.empty());
        UUID foreignDeviceId = UUID.randomUUID();

        ApiException e = assertThrows(ApiException.class,
                () -> service.login(new LoginRequest("x@y.com", "nimportequoi", DEVICE, foreignDeviceId), IP));

        assertEquals("INVALID_CREDENTIALS", e.getCode());
        verify(auditService).log(null, null, AuditEvent.LOGIN_FAIL, IP, null);
        verifyNoInteractions(deviceService);
    }

    @Test
    void loginLocksAccountAfterFiveFailuresAndAuditsEachFailure() {
        UUID userId = UUID.randomUUID();
        User user = userWithId(userId);
        when(users.findByEmailIgnoreCase("a@b.com")).thenReturn(Optional.of(user));

        for (int i = 0; i < 5; i++) {
            assertThrows(ApiException.class,
                    () -> service.login(new LoginRequest("a@b.com", "mauvais", DEVICE, null), IP));
        }
        assertTrue(user.isLocked());
        verify(auditService, times(5)).log(userId, null, AuditEvent.LOGIN_FAIL, IP, null);

        ApiException e = assertThrows(ApiException.class,
            () -> service.login(new LoginRequest("a@b.com", "MotDePasse2026!", DEVICE, null), IP));
        assertEquals(HttpStatus.LOCKED, e.getStatus());
        verify(auditService, times(6)).log(userId, null, AuditEvent.LOGIN_FAIL, IP, null);
        verifyNoInteractions(deviceService, otp);
    }

    @Test
    void loginWhenOtpSendCodeThrows429DoesNotRegisterOrTouchDevice() {
        UUID userId = UUID.randomUUID();
        User user = userWithId(userId);
        when(users.findByEmailIgnoreCase("a@b.com")).thenReturn(Optional.of(user));
        doThrow(new ApiException(HttpStatus.TOO_MANY_REQUESTS, "OTP_RESEND_TOO_SOON", "wait"))
                .when(otp).sendCode(user);

        ApiException e = assertThrows(ApiException.class,
                () -> service.login(new LoginRequest("a@b.com", "MotDePasse2026!", DEVICE, null), IP));

        assertEquals("OTP_RESEND_TOO_SOON", e.getCode());
        verify(deviceService, never()).register(any(), any(), any(), any(), any());
        verify(deviceService, never()).touch(any(), any());
        verify(auditService, never()).log(any(), any(), eq(AuditEvent.LOGIN_OK), any(), any());
    }

    @Test
    void loginWithNewDeviceRegistersDeviceAfterOtpResetsCounterAndAuditsLoginOk() {
        UUID userId = UUID.randomUUID();
        UUID newDeviceId = UUID.randomUUID();
        User user = userWithId(userId);
        user.setFailedAttempts(3);
        when(users.findByEmailIgnoreCase("a@b.com")).thenReturn(Optional.of(user));
        when(deviceService.register(userId, "Google", "Pixel 8", "Android 15", IP))
                .thenReturn(device(userId, newDeviceId, false));

        StepResponse res = service.login(new LoginRequest("a@b.com", "MotDePasse2026!", DEVICE, null), IP);

        assertEquals(Step.OTP, res.nextStep());
        assertEquals(newDeviceId, res.deviceId());
        assertEquals(newDeviceId, JwtService.deviceIdOf(jwt.parse(res.stepToken())));
        assertEquals(0, user.getFailedAttempts());

        InOrder order = inOrder(otp, deviceService, auditService);
        order.verify(otp).sendCode(user);
        order.verify(deviceService).register(userId, "Google", "Pixel 8", "Android 15", IP);
        order.verify(auditService).log(userId, newDeviceId, AuditEvent.LOGIN_OK, IP, null);
    }

    @Test
    void loginReusesOwnedDeviceIdAndCallsTouch() {
        UUID userId = UUID.randomUUID();
        UUID ownedDeviceId = UUID.randomUUID();
        User user = userWithId(userId);
        Device existing = device(userId, ownedDeviceId, true);
        when(users.findByEmailIgnoreCase("a@b.com")).thenReturn(Optional.of(user));
        when(deviceService.listForUser(userId)).thenReturn(List.of(existing));
        when(deviceService.touch(ownedDeviceId, IP)).thenReturn(existing);

        StepResponse res = service.login(
                new LoginRequest("a@b.com", "MotDePasse2026!", DEVICE, ownedDeviceId), IP);

        assertEquals(ownedDeviceId, res.deviceId());
        assertEquals(ownedDeviceId, JwtService.deviceIdOf(jwt.parse(res.stepToken())));
        verify(deviceService).touch(ownedDeviceId, IP);
        verify(deviceService, never()).register(any(), any(), any(), any(), any());
        verify(auditService).log(userId, ownedDeviceId, AuditEvent.LOGIN_OK, IP, null);
    }

    @Test
    void loginWithDeviceIdOfAnotherAccountRegistersNewDeviceWithoutError() {
        UUID userId = UUID.randomUUID();
        UUID ownDeviceId = UUID.randomUUID();
        UUID foreignDeviceId = UUID.randomUUID();
        UUID registeredDeviceId = UUID.randomUUID();
        User user = userWithId(userId);

        when(users.findByEmailIgnoreCase("a@b.com")).thenReturn(Optional.of(user));
        when(deviceService.listForUser(userId)).thenReturn(List.of(device(userId, ownDeviceId, true)));
        when(deviceService.register(userId, "Google", "Pixel 8", "Android 15", IP))
                .thenReturn(device(userId, registeredDeviceId, false));

        StepResponse res = service.login(
                new LoginRequest("a@b.com", "MotDePasse2026!", DEVICE, foreignDeviceId), IP);

        assertEquals(registeredDeviceId, res.deviceId());
        assertEquals(registeredDeviceId, JwtService.deviceIdOf(jwt.parse(res.stepToken())));
        verify(deviceService, never()).touch(any(), any());
        verify(deviceService).register(userId, "Google", "Pixel 8", "Android 15", IP);
        verify(auditService).log(userId, registeredDeviceId, AuditEvent.LOGIN_OK, IP, null);
    }

    @Test
    void verifyOtpAtRegistrationMarksFirstDeviceTrustedCreatesSessionAnd10BackupCodes() {
        UUID userId = UUID.randomUUID();
        UUID deviceId = UUID.randomUUID();
        User user = userWithId(userId); // status = PENDING
        List<String> codes = List.of(
                "AAAA-BBBB-2222", "CCCC-DDDD-3333", "EEEE-FFFF-4444", "GGGG-HHHH-5555", "JJJJ-KKKK-6666",
                "MMMM-NNNN-7777", "PPPP-QQQQ-8888", "RRRR-SSSS-9999", "TTTT-VVVV-2345", "WWWW-XXXX-6789");

        when(deviceService.listForUser(userId)).thenReturn(List.of(device(userId, deviceId, false)));
        when(users.findById(userId)).thenReturn(Optional.of(user));
        when(sessions.create(user, deviceId)).thenReturn(new SessionTokens("access-1", "refresh-1"));
        when(backupCodeService.generateForUser(userId, deviceId, IP)).thenReturn(codes);

        StepResponse res = service.verifyOtp(userId, deviceId, "123456", IP);

        verify(otp).verify(userId, "123456");
        assertEquals(UserStatus.ACTIVE, user.getStatus());
        verify(deviceService).markTrusted(userId, deviceId, IP);
        verify(sessions).create(user, deviceId);
        verify(backupCodeService).generateForUser(userId, deviceId, IP);
        verify(auditService).log(userId, deviceId, AuditEvent.OTP_OK, IP, null);

        assertNull(res.stepToken());
        assertNull(res.nextStep());
        assertEquals("access-1", res.accessToken());
        assertEquals("refresh-1", res.refreshToken());
        assertEquals(10, res.backupCodes().size());
        assertEquals(deviceId, res.deviceId());
    }

    @Test
    void verifyOtpOnSubsequentLoginReturnsQrStepWithDidAndDoesNotIssueSessionOrCodes() {
        UUID userId = UUID.randomUUID();
        UUID trustedDeviceId = UUID.randomUUID();
        UUID newDeviceId = UUID.randomUUID();
        User user = userWithId(userId);
        user.setStatus(UserStatus.ACTIVE);

        when(deviceService.listForUser(userId)).thenReturn(List.of(
                device(userId, trustedDeviceId, true),
                device(userId, newDeviceId, false)));
        when(users.findById(userId)).thenReturn(Optional.of(user));

        StepResponse res = service.verifyOtp(userId, newDeviceId, "123456", IP);

        verify(otp).verify(userId, "123456");
        verify(auditService).log(userId, newDeviceId, AuditEvent.OTP_OK, IP, null);
        verify(deviceService, never()).markTrusted(any(), any(), any());
        verifyNoInteractions(sessions, backupCodeService);

        assertEquals(Step.QR, res.nextStep());
        assertEquals(newDeviceId, res.deviceId());
        assertEquals(newDeviceId, JwtService.deviceIdOf(jwt.parse(res.stepToken())));
        assertNull(res.accessToken());
        assertNull(res.refreshToken());
        assertNull(res.backupCodes());
    }

    @Test
    void verifyOtpWithoutDeviceIdOrForeignDeviceThrows401TokenInvalid() {
        UUID userId = UUID.randomUUID();
        UUID foreignDeviceId = UUID.randomUUID();
        UUID ownedDeviceId = UUID.randomUUID();

        ApiException missing = assertThrows(ApiException.class,
                () -> service.verifyOtp(userId, null, "123456", IP));
        assertEquals(HttpStatus.UNAUTHORIZED, missing.getStatus());
        assertEquals("TOKEN_INVALID", missing.getCode());

        when(deviceService.listForUser(userId)).thenReturn(List.of(device(userId, ownedDeviceId, false)));
        ApiException foreign = assertThrows(ApiException.class,
                () -> service.verifyOtp(userId, foreignDeviceId, "123456", IP));
        assertEquals(HttpStatus.UNAUTHORIZED, foreign.getStatus());
        assertEquals("TOKEN_INVALID", foreign.getCode());

        verifyNoInteractions(otp, users, sessions, backupCodeService);
    }

    @Test
    void verifyOtpPropagatesWrongCodeAndLogsOtpFail() {
        UUID userId = UUID.randomUUID();
        UUID deviceId = UUID.randomUUID();
        when(deviceService.listForUser(userId)).thenReturn(List.of(device(userId, deviceId, false)));
        doThrow(new ApiException(HttpStatus.BAD_REQUEST, "OTP_INVALID", "x")).when(otp).verify(userId, "000000");

        ApiException ex = assertThrows(ApiException.class,
                () -> service.verifyOtp(userId, deviceId, "000000", IP));

        assertEquals("OTP_INVALID", ex.getCode());
        verify(auditService).log(userId, deviceId, AuditEvent.OTP_FAIL, IP, null);
        verify(users, never()).findById(any());
        verifyNoInteractions(sessions, backupCodeService);
    }

    @Test
    void loginAndVerifyOtpDeclareNoRollbackForApiExceptionSoFailuresPersist() throws NoSuchMethodException {
        Method loginMethod = AuthService.class.getMethod("login", LoginRequest.class, String.class);
        Transactional loginTx = loginMethod.getAnnotation(Transactional.class);
        assertNotNull(loginTx);
        assertTrue(Arrays.asList(loginTx.noRollbackFor()).contains(ApiException.class));

        Method verifyMethod = AuthService.class.getMethod(
                "verifyOtp", UUID.class, UUID.class, String.class, String.class);
        Transactional verifyTx = verifyMethod.getAnnotation(Transactional.class);
        assertNotNull(verifyTx);
        assertTrue(Arrays.asList(verifyTx.noRollbackFor()).contains(ApiException.class));
    }

    private User userWithId(UUID id) {
        User u = new User("a@b.com", "Koffi", "Adjovi", encoder.encode("MotDePasse2026!"));
        ReflectionTestUtils.setField(u, "id", id);
        return u;
    }

    private static Device device(UUID userId, UUID deviceId, boolean trusted) {
        Device d = new Device(userId, "Google", "Pixel 8", "Android 15", IP);
        d.setId(deviceId);
        d.setTrusted(trusted);
        return d;
    }
}
