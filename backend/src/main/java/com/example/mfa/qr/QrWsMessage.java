package com.example.mfa.qr;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record QrWsMessage(String status, String accessToken, String refreshToken) {
}
