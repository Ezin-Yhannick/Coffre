package com.example.mfa.qr;

import java.time.Instant;
import java.util.UUID;

public record QrChallengeResponse(UUID challengeId, String payload, Instant expiresAt) {
}
