package com.example.mfa.qr;

import java.util.UUID;

public interface QrTokenIssuer {

    TokenPair issueFor(UUID userId, UUID deviceId);
}
