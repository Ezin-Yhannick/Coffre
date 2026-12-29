package com.example.mfa.user;

import com.example.mfa.audit.AuditEvent;
import com.example.mfa.audit.AuditService;
import com.example.mfa.auth.SessionService;
import com.example.mfa.common.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class UserService {

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final SessionService sessions;
    private final AuditService audit;

    public UserService(UserRepository users, PasswordEncoder encoder, SessionService sessions, AuditService audit) {
        this.users = users;
        this.encoder = encoder;
        this.sessions = sessions;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public ProfileResponse getProfile(UUID userId){
        return ProfileResponse.from(load(userId));
    }

    @Transactional
    public ProfileResponse updateProfile(UUID userId, UpdateProfileRequest request){
        User user = load(userId);
        user.setFirstName(request.firstName().trim());
        user.setLastName(request.lastname().trim());
        user.setPhone(request.phone() == null ? null : request.phone().trim());
        return ProfileResponse.from(users.save(user));
    }

    /** Change le mot de passe, puis coupe toutes les sessions : il faudra se reconnecter partout. */
    @Transactional
    public void changePassword(UUID userId, UUID deviceId, ChangePasswordRequest req, String ip) {
        User user = load(userId);

        if (user.getPasswordHash() == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "NO_PASSWORD",
                    "Ce compte n'a pas de mot de passe (connexion via un fournisseur externe).");
        }
        if (!encoder.matches(req.currentPassword(), user.getPasswordHash())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_CURRENT_PASSWORD",
                    "Le mot de passe actuel est incorrect.");
        }
        PasswordPolicy.requireStrong(req.newPassword());
        if (req.newPassword().equals(req.currentPassword())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "SAME_PASSWORD",
                    "Le nouveau mot de passe doit être différent de l'ancien.");
        }

        user.setPasswordHash(encoder.encode(req.newPassword()));
        users.save(user);
        sessions.logoutAll(userId);
        audit.log(userId, deviceId, AuditEvent.PASSWORD_CHANGED, ip, null);
    }

    private User load(UUID userId){
        return users.findById(userId).orElseThrow(()->
                new ApiException(HttpStatus.UNAUTHORIZED,"UNAUTHORIZED","Session invalide. Reconnectez-vous."));
    }
}
