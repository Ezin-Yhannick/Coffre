package com.example.mfa;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.example.mfa.auth.JwtService;
import com.example.mfa.auth.Step;
import com.example.mfa.auth.StepTokenFilter;
import jakarta.servlet.FilterChain;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class StepTokenFilterTest {

    private final JwtService jwt = new JwtService("test-secret-test-secret-test-secret-123", 15);
    private final StepTokenFilter filter = new StepTokenFilter(jwt);

    @Test
    void qrRoutesRequireQrStep() {
        assertEquals(Step.QR, StepTokenFilter.requiredStep("/ws/qr"));
        assertEquals(Step.QR, StepTokenFilter.requiredStep("/api/auth/backup-code/verify"));
    }

    @Test
    void otpStepTokenIsRejectedWith403OnQrRoutes() throws Exception {
        String otpToken = jwt.issueStepToken(UUID.randomUUID(), UUID.randomUUID(), Step.OTP);

        for (String path : new String[] {"/ws/qr", "/api/auth/backup-code/verify"}) {
            MockHttpServletRequest req = new MockHttpServletRequest("POST", path);
            req.setRequestURI(path);
            req.addHeader("Authorization", "Bearer " + otpToken);
            MockHttpServletResponse res = new MockHttpServletResponse();
            FilterChain chain = mock(FilterChain.class);

            filter.doFilter(req, res, chain);

            assertEquals(403, res.getStatus());
            assertTrue(res.getContentAsString().contains("WRONG_STEP"));
            verifyNoInteractions(chain);
        }
    }

    @Test
    void validQrStepTokenWithDidSetsUserAndDeviceAttributes() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID deviceId = UUID.randomUUID();
        String qrToken = jwt.issueStepToken(userId, deviceId, Step.QR);

        for (String path : new String[] {"/ws/qr", "/api/auth/backup-code/verify"}) {
            MockHttpServletRequest req = new MockHttpServletRequest("POST", path);
            req.setRequestURI(path);
            req.addHeader("Authorization", "Bearer " + qrToken);
            MockHttpServletResponse res = new MockHttpServletResponse();
            FilterChain chain = mock(FilterChain.class);

            filter.doFilter(req, res, chain);

            assertEquals(200, res.getStatus());
            assertEquals(userId, req.getAttribute(StepTokenFilter.USER_ID_ATTRIBUTE));
            assertEquals(deviceId, req.getAttribute(StepTokenFilter.DEVICE_ID_ATTRIBUTE));
            verify(chain).doFilter(req, res);
        }
    }

    @Test
    void validQrStepTokenWithoutDidSetsOnlyUserAttribute() throws Exception {
        UUID userId = UUID.randomUUID();
        String qrToken = jwt.issueStepToken(userId, Step.QR);

        MockHttpServletRequest req = new MockHttpServletRequest("POST", "/api/auth/backup-code/verify");
        req.setRequestURI("/api/auth/backup-code/verify");
        req.addHeader("Authorization", "Bearer " + qrToken);
        MockHttpServletResponse res = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(req, res, chain);

        assertEquals(200, res.getStatus());
        assertEquals(userId, req.getAttribute(StepTokenFilter.USER_ID_ATTRIBUTE));
        assertNull(req.getAttribute(StepTokenFilter.DEVICE_ID_ATTRIBUTE));
        verify(chain).doFilter(req, res);
    }

    @Test
    void wsQrMatchesStrictlyAndRejectsSubpathsFromStepFilter() {
        assertEquals(Step.QR, StepTokenFilter.requiredStep("/ws/qr"));
        assertNull(StepTokenFilter.requiredStep("/ws/qr/extra"));
        assertNull(StepTokenFilter.requiredStep("/ws/qr-other"));
    }

    @Test
    void encodedStepRoutesAreFilteredUsingDecodedPath() throws Exception {
        UUID userId = UUID.randomUUID();
        String otpToken = jwt.issueStepToken(userId, UUID.randomUUID(), Step.OTP);

        MockHttpServletRequest encodedQrReq = new MockHttpServletRequest("POST", "/api/auth/backup-code/%76erify");
        encodedQrReq.setRequestURI("/api/auth/backup-code/%76erify");
        encodedQrReq.addHeader("Authorization", "Bearer " + otpToken);
        MockHttpServletResponse encodedQrRes = new MockHttpServletResponse();
        FilterChain qrChain = mock(FilterChain.class);

        filter.doFilter(encodedQrReq, encodedQrRes, qrChain);
        assertEquals(403, encodedQrRes.getStatus());
        verifyNoInteractions(qrChain);

        MockHttpServletRequest encodedWsReq = new MockHttpServletRequest("GET", "/ws/%71r");
        encodedWsReq.setRequestURI("/ws/%71r");
        MockHttpServletResponse encodedWsRes = new MockHttpServletResponse();
        FilterChain wsChain = mock(FilterChain.class);

        filter.doFilter(encodedWsReq, encodedWsRes, wsChain);
        assertEquals(401, encodedWsRes.getStatus());
        verifyNoInteractions(wsChain);
    }
}
