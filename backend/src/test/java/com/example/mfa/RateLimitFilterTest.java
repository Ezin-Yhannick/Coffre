package com.example.mfa;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.example.mfa.config.RateLimitFilter;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class RateLimitFilterTest {

    private MockHttpServletResponse call(RateLimitFilter filter, String ip, String path, FilterChain chain)
            throws Exception {
        MockHttpServletRequest req = new MockHttpServletRequest("POST", path);
        req.setRequestURI(path);
        req.setRemoteAddr(ip);
        MockHttpServletResponse res = new MockHttpServletResponse();
        filter.doFilter(req, res, chain);
        return res;
    }

    @Test
    void blocksAfterTheLimitWithRetryAfter() throws Exception {
        RateLimitFilter filter = new RateLimitFilter(3, 60);
        FilterChain chain = mock(FilterChain.class);

        for (int i = 0; i < 3; i++) {
            assertEquals(200, call(filter, "1.1.1.1", "/api/auth/login", chain).getStatus());
        }
        MockHttpServletResponse blocked = call(filter, "1.1.1.1", "/api/auth/login", chain);

        assertEquals(429, blocked.getStatus());
        assertNotNull(blocked.getHeader("Retry-After"));
        assertTrue(blocked.getContentAsString().contains("RATE_LIMITED"));
        verify(chain, times(3)).doFilter(any(), any());
    }

    @Test
    void eachIpHasItsOwnCounter() throws Exception {
        RateLimitFilter filter = new RateLimitFilter(1, 60);
        FilterChain chain = mock(FilterChain.class);

        assertEquals(200, call(filter, "1.1.1.1", "/api/auth/login", chain).getStatus());
        assertEquals(200, call(filter, "2.2.2.2", "/api/auth/login", chain).getStatus());
        assertEquals(429, call(filter, "1.1.1.1", "/api/auth/login", chain).getStatus());
    }

    @Test
    void otherRoutesAreNotLimited() throws Exception {
        RateLimitFilter filter = new RateLimitFilter(1, 60);
        FilterChain chain = mock(FilterChain.class);

        for (int i = 0; i < 5; i++) {
            assertEquals(200, call(filter, "1.1.1.1", "/api/health", chain).getStatus());
        }
    }

    @Test
    void encodedPathSharesRateLimitBucketWithDecodedRoute() throws Exception {
        RateLimitFilter filter = new RateLimitFilter(2, 60);
        FilterChain chain = mock(FilterChain.class);

        assertEquals(200, call(filter, "1.1.1.1", "/api/auth/login", chain).getStatus());
        assertEquals(200, call(filter, "1.1.1.1", "/api/auth/%6Cogin", chain).getStatus());
        assertEquals(429, call(filter, "1.1.1.1", "/api/auth/%6Cogin", chain).getStatus());
        verify(chain, times(2)).doFilter(any(), any());
    }

    @Test
    void backupCodeQrAndWsQrRoutesAreRateLimited() throws Exception {
        String[] routes = {
            "/api/auth/backup-code/verify",
            "/api/auth/qr/challenge",
            "/api/auth/qr/approve",
            "/ws/qr"
        };
        for (String route : routes) {
            RateLimitFilter filter = new RateLimitFilter(2, 60);
            FilterChain chain = mock(FilterChain.class);

            assertEquals(200, call(filter, "1.1.1.1", route, chain).getStatus());
            assertEquals(200, call(filter, "1.1.1.1", route, chain).getStatus());
            MockHttpServletResponse blocked = call(filter, "1.1.1.1", route, chain);
            assertEquals(429, blocked.getStatus(), "Expected 429 on " + route);
            verify(chain, times(2)).doFilter(any(), any());
        }
    }
}
