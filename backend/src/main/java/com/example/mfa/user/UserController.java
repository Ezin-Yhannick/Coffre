package com.example.mfa.user;

import com.example.mfa.auth.JwtService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/me")
public class UserController {

    private final UserService users;

    public UserController(UserService users) {
        this.users = users;
    }

    @GetMapping
    public ProfileResponse me(@AuthenticationPrincipal Jwt jwt) {
        return users.getProfile(userId(jwt));
    }

    @PutMapping
    public ProfileResponse updateMe(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody UpdateProfileRequest req) {
        return users.updateProfile(userId(jwt), req);
    }

    @PutMapping("/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(@AuthenticationPrincipal Jwt jwt,
                               @Valid @RequestBody ChangePasswordRequest req,
                               HttpServletRequest request) {
        users.changePassword(userId(jwt), JwtService.deviceIdOf(jwt.getClaims()), req, request.getRemoteAddr());
    }

    /** L'identité vient du jeton d'accès vérifié par Spring Security, jamais de la requête. */
    private static UUID userId(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    } 
}