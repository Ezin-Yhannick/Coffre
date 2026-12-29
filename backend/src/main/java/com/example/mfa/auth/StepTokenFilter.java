package com.example.mfa.auth;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.UrlPathHelper;

@Component
public class StepTokenFilter extends OncePerRequestFilter {

    public static final String USER_ID_ATTRIBUTE = "stepUserId";
    public static final String DEVICE_ID_ATTRIBUTE = "stepDeviceId";
    private static final UrlPathHelper URL_PATH_HELPER = new UrlPathHelper();

    private final JwtService jwt;

    public StepTokenFilter(JwtService jwt) {
        this.jwt = jwt;
    }

    public static Step requiredStep(String path) {
        if (path == null) {
            return null;
        }
        if (path.startsWith("/api/auth/otp/")) {
            return Step.OTP;
        }
        if (path.startsWith("/api/auth/qr/challenge")
                || path.startsWith("/api/auth/qr/status")
                || "/ws/qr".equals(path)
                || path.startsWith("/api/auth/backup-code/")) {
            return Step.QR;
        }
        return null; // route non concernée par ce filtre
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return requiredStep(URL_PATH_HELPER.getPathWithinApplication(request)) == null;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {

        String header = request.getHeader("Authorization");
        if (header == null || !header.startsWith("Bearer ")) {
            reject(response, 401, "TOKEN_MISSING", "Jeton d'étape manquant.");
            return;
        }

        Claims claims;
        try {
            claims = jwt.parse(header.substring("Bearer ".length()));
        } catch (JwtException | IllegalArgumentException e) {
            reject(response, 401, "TOKEN_INVALID", "Jeton invalide ou expiré. Recommencez la connexion.");
            return;
        }

        boolean isStepToken = "step".equals(claims.get("typ", String.class));
        String path = URL_PATH_HELPER.getPathWithinApplication(request);
        boolean rightStep = requiredStep(path).name().equals(claims.get("step", String.class));
        if (!isStepToken || !rightStep) {
            reject(response, 403, "WRONG_STEP", "Ce jeton ne permet pas cette étape.");
            return;
        }

        request.setAttribute(USER_ID_ATTRIBUTE, UUID.fromString(claims.getSubject()));
        UUID deviceId = JwtService.deviceIdOf(claims);
        if (deviceId != null) {
            request.setAttribute(DEVICE_ID_ATTRIBUTE, deviceId);
        }
        chain.doFilter(request, response);
    }

    private void reject(HttpServletResponse response, int status, String code, String message) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write("{\"code\":\"" + code + "\",\"message\":\"" + message + "\"}");
    }
}