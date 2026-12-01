package com.example.mfa.auth;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, UUID> {

    /** Retrouve un jeton à partir de son empreinte SHA-256. */
    Optional<RefreshToken> findByTokenHash(String tokenHash);

    /** Révoque d'un coup toutes les sessions encore actives d'un utilisateur (« se déconnecter partout »). */
    @Modifying
    @Query("update RefreshToken t set t.revoked = true where t.userId = :userId and t.revoked = false")
    int revokeAllByUserId(@Param("userId") UUID userId);
}