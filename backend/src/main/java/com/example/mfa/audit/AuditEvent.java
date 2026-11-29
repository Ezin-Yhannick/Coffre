package com.example.mfa.audit;

public enum AuditEvent {
    LOGIN_OK,
    LOGIN_FAIL,
    OTP_OK,
    OTP_FAIL,
    QR_CREATED,
    QR_APPROVED,
    QR_DENIED,
    DEVICE_ADDED,
    DEVICE_REMOVED,
    DEVICE_TRUSTED,
    PASSWORD_CHANGED
}
