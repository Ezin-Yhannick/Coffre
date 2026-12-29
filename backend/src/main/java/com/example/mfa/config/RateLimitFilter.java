package com.example.mfa.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.UrlPathHelper;

@Component
public class RateLimitFilter extends OncePerRequestFilter {

    private static final List<String> LIMITED_PREFIXES = List.of(
            "/api/auth/login",
            "/api/auth/register",
            "/api/auth/otp/",
            "/api/auth/refresh",
            "/api/auth/backup-code/",
            "/api/auth/qr/",
            "/ws/qr",
            "/api/me/password");

    private static final UrlPathHelper URL_PATH_HELPER = new UrlPathHelper();
    private static final int CLEANUP_THRESHOLD = 10_000;

    private record Window(long startMs, int count) {}

    private final Map<String, Window> windows = new ConcurrentHashMap<>();
    private final int maxRequests;
    private final long windowMs;

    public RateLimitFilter(@Value("${app.rate-limit.max-requests}") int maxRequests,
                           @Value("${app.rate-limit.window-seconds}") long windowSeconds) {
        this.maxRequests = maxRequests;
        this.windowMs = windowSeconds * 1000;
    }

    private static String limitedPrefix(String path) {
        if (path == null) {
            return null;
        }
        for (String prefix : LIMITED_PREFIXES) {
            if (path.startsWith(prefix)) {
                return prefix;
            }
        }
        return null;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return limitedPrefix(URL_PATH_HELPER.getPathWithinApplication(request)) == null;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {

        long now = System.currentTimeMillis();
        if (windows.size() > CLEANUP_THRESHOLD) {
            windows.entrySet().removeIf(e -> now - e.getValue().startMs() >= windowMs);
        }

        // getRemoteAddr et non X-Forwarded-For : cet en-tête peut être falsifié par le client.
        String path = URL_PATH_HELPER.getPathWithinApplication(request);
        String key = request.getRemoteAddr() + "|" + limitedPrefix(path);
        Window window = windows.compute(key, (k, old) ->
                (old == null || now - old.startMs() >= windowMs) ? new Window(now, 1) : new Window(old.startMs(), old.count() + 1));

        if (window.count() > maxRequests) {
            long retryAfter = Math.max(1, (window.startMs() + windowMs - now + 999) / 1000);
            response.setStatus(429);
            response.setHeader("Retry-After", String.valueOf(retryAfter));
            response.setContentType("application/json");
            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
            response.getWriter().write("{\"code\":\"RATE_LIMITED\",\"message\":\"Trop de requêtes. Réessayez dans "
                    + retryAfter + " secondes.\"}");
            return;
        }
        chain.doFilter(request, response);
    }
}