package com.example.mfa.qr;

import com.example.mfa.common.ApiException;
import org.springframework.http.HttpStatus;

public class UnauthenticatedCallerException extends ApiException {

    public UnauthenticatedCallerException(String message) {
        super(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", message);
    }
}
