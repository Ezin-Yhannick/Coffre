package com.example.mfa.auth;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OtpRepository extends JpaRepository<OtpCode, UUID> {

    /** Le code le plus récent de l'utilisateur : c'est le seul qui doit être accepté. */
    Optional<OtpCode> findFirstByUserIdOrderByCreatedAtDesc(UUID userId);
}