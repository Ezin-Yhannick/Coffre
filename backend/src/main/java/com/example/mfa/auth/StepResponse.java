package com.example.mfa.auth;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;
import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record StepResponse(
        String stepToken,
        Step nextStep,
        String accessToken,
        String refreshToken,
        List<String> backupCodes,
        UUID deviceId) {

    public StepResponse(String stepToken, Step nextStep, UUID deviceId) {
        this(stepToken, nextStep, null, null, null, deviceId);
    }

    public static StepResponse session(SessionTokens tokens, List<String> backupCodes, UUID deviceId) {
        return new StepResponse(null, null, tokens.accessToken(), tokens.refreshToken(), backupCodes, deviceId);
    }
}
