package com.example.mfa.qr;

import java.util.UUID;

public record CallerIdentity(UUID userId, UUID deviceId) {
}
