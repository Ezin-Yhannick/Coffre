package com.example.mfa.user;

import java.time.Instant;
import java.util.UUID;

/** Ce que l'API renvoie sur un utilisateur. Volontairement sans mot de passe, sans compteur d'échecs ni verrouillage. */
public record ProfileResponse(
        UUID id,
        String email,
        String firstName,
        String lastName,
        String phone,
        Role role,
        Instant createdAt) {

    public static ProfileResponse from(User user) {
        return new ProfileResponse(user.getId(), user.getEmail(), user.getFirstName(), user.getLastName(),
                user.getPhone(), user.getRole(), user.getCreatedAt());
    }
}