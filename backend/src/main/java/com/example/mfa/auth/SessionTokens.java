package com.example.mfa.auth;

/** Les deux jetons remis au client à la fin des trois facteurs. */
public record SessionTokens(String accessToken, String refreshToken) {
}
