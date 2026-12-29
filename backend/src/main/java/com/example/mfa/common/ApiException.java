package com.example.mfa.common;

import org.springframework.http.HttpStatus;

/** Erreur métier renvoyée au client sous la forme {code, message}. */
public class ApiException extends RuntimeException {
    private final HttpStatus status;
    private final String code;

    public ApiException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public HttpStatus getStatus() { return status; }
    public String getCode() { return code; }
}
