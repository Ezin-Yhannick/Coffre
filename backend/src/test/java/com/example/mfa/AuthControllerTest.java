package com.example.mfa;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.mfa.auth.*;
import com.example.mfa.common.ApiException;
import com.example.mfa.common.GlobalExceptionHandler;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

@ExtendWith(MockitoExtension.class)
class AuthControllerTest {

    @Mock
    private AuthService authService;

    @Mock
    private SessionService sessionService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        AuthController controller = new AuthController(authService, sessionService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void registerRequiresValidDeviceAndRejectsOversizedDeviceFields() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"a@b.com\",\"password\":\"MotDePasse2026!\",\"firstName\":\"A\",\"lastName\":\"B\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        String tooLongOs = "x".repeat(51);
        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"a@b.com\",\"password\":\"MotDePasse2026!\",\"firstName\":\"A\",\"lastName\":\"B\","
                        + "\"device\":{\"brand\":\"Google\",\"model\":\"Pixel\",\"osVersion\":\"" + tooLongOs + "\"}}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        verifyNoInteractions(authService);
    }

    @Test
    void loginRequiresValidDeviceAndOmitsNullResponseFields() throws Exception {
        UUID deviceId = UUID.randomUUID();
        when(authService.login(any(LoginRequest.class), eq("192.0.2.10")))
                .thenReturn(new StepResponse("otp-step-token", Step.OTP, deviceId));

        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"a@b.com\",\"password\":\"MotDePasse2026!\","
                        + "\"device\":{\"brand\":\"Google\",\"model\":\"Pixel 8\",\"osVersion\":\"15\"}}")
                .with(req -> {
                    req.setRemoteAddr("192.0.2.10");
                    return req;
                }))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stepToken").value("otp-step-token"))
                .andExpect(jsonPath("$.nextStep").value("OTP"))
                .andExpect(jsonPath("$.deviceId").value(deviceId.toString()))
                .andExpect(jsonPath("$.accessToken").doesNotExist())
                .andExpect(jsonPath("$.refreshToken").doesNotExist())
                .andExpect(jsonPath("$.backupCodes").doesNotExist());
    }

    @Test
    void verifyOtpRegistrationReturnsSessionWithNoStoreAndOmitsStepFields() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID deviceId = UUID.randomUUID();
        List<String> codes = List.of("AAAA-BBBB-2222", "CCCC-DDDD-3333");
        when(authService.verifyOtp(userId, deviceId, "123456", "192.0.2.10"))
                .thenReturn(StepResponse.session(new SessionTokens("acc", "ref"), codes, deviceId));

        mockMvc.perform(post("/api/auth/otp/verify")
                .requestAttr(StepTokenFilter.USER_ID_ATTRIBUTE, userId)
                .requestAttr(StepTokenFilter.DEVICE_ID_ATTRIBUTE, deviceId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"code\":\"123456\"}")
                .with(req -> {
                    req.setRemoteAddr("192.0.2.10");
                    return req;
                }))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.accessToken").value("acc"))
                .andExpect(jsonPath("$.refreshToken").value("ref"))
                .andExpect(jsonPath("$.backupCodes.length()").value(2))
                .andExpect(jsonPath("$.deviceId").value(deviceId.toString()))
                .andExpect(jsonPath("$.stepToken").doesNotExist())
                .andExpect(jsonPath("$.nextStep").doesNotExist());
    }

    @Test
    void verifyOtpWithoutDeviceAttributeDelegatesToServiceAndReturns401TokenInvalid() throws Exception {
        UUID userId = UUID.randomUUID();
        when(authService.verifyOtp(userId, null, "123456", "192.0.2.10"))
                .thenThrow(new ApiException(HttpStatus.UNAUTHORIZED, "TOKEN_INVALID", "invalid"));

        mockMvc.perform(post("/api/auth/otp/verify")
                .requestAttr(StepTokenFilter.USER_ID_ATTRIBUTE, userId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"code\":\"123456\"}")
                .with(req -> {
                    req.setRemoteAddr("192.0.2.10");
                    return req;
                }))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("TOKEN_INVALID"));

        verify(authService).verifyOtp(userId, null, "123456", "192.0.2.10");
    }
}
