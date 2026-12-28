package com.example.mfa.qr;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.UNAUTHORIZED)
public class UnauthenticatedCallerException extends RuntimeException {

    public UnauthenticatedCallerException(String message) {
        super(message);
    }
}
