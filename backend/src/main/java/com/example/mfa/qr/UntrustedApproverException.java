package com.example.mfa.qr;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.FORBIDDEN)
public class UntrustedApproverException extends RuntimeException {

    public UntrustedApproverException(String message) {
        super(message);
    }
}
