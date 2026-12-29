package com.example.mfa;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.example.mfa.auth.OtpCode;
import com.example.mfa.auth.OtpRepository;
import com.example.mfa.auth.OtpService;
import com.example.mfa.common.ApiException;
import com.example.mfa.mail.MailService;
import com.example.mfa.user.User;
import java.lang.reflect.Method;
import java.time.Instant;
import java.util.Arrays;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.annotation.Transactional;

class OtpServiceTest {

    @Test
    void sendCodeHasNoRollbackForApiExceptionAndRejectsResendWithin60s() {
        OtpRepository otps = mock(OtpRepository.class);
        PasswordEncoder encoder = mock(PasswordEncoder.class);
        MailService mail = mock(MailService.class);
        OtpService service = new OtpService(otps, encoder, mail, 5, 5, 60);

        User user = new User("a@b.com", "Koffi", "Adjovi", "hash");
        UUID userId = UUID.randomUUID();
        ReflectionTestUtils.setField(user, "id", userId);

        OtpCode recent = new OtpCode(userId, "codeHash", Instant.now().plusSeconds(300));
        when(otps.findFirstByUserIdOrderByCreatedAtDesc(userId)).thenReturn(Optional.of(recent));

        ApiException ex = assertThrows(ApiException.class, () -> service.sendCode(user));
        assertEquals(HttpStatus.TOO_MANY_REQUESTS, ex.getStatus());
        assertEquals("OTP_RESEND_TOO_SOON", ex.getCode());
        verify(otps, never()).save(any());
        verifyNoInteractions(mail);
    }

    @Test
    void sendCodeAndVerifyDeclareNoRollbackForApiException() throws NoSuchMethodException {
        Method sendCode = OtpService.class.getMethod("sendCode", User.class);
        Transactional sendTx = sendCode.getAnnotation(Transactional.class);
        assertNotNull(sendTx);
        assertTrue(Arrays.asList(sendTx.noRollbackFor()).contains(ApiException.class));

        Method verify = OtpService.class.getMethod("verify", UUID.class, String.class);
        Transactional verifyTx = verify.getAnnotation(Transactional.class);
        assertNotNull(verifyTx);
        assertTrue(Arrays.asList(verifyTx.noRollbackFor()).contains(ApiException.class));
    }
}
