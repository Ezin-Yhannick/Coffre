package com.example.mfa.qr;

import jakarta.servlet.http.HttpServletRequest;

public interface CallerIdentityResolver {

    CallerIdentity resolveStepToken(HttpServletRequest request);

    CallerIdentity resolveAccessToken(HttpServletRequest request);
}
