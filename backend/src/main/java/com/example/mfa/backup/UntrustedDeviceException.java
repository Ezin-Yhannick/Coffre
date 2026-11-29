package com.example.mfa.backup;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.FORBIDDEN)
public class UntrustedDeviceException extends RuntimeException {

    private static final String MESSAGE = "Trusted device required";

    public UntrustedDeviceException() {
        super(MESSAGE);
    }
}
