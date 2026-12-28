package com.example.mfa.qr;

import java.util.UUID;

public record QrDecisionEvent(UUID challengeId, UUID userId, QrStatus status) {
}
