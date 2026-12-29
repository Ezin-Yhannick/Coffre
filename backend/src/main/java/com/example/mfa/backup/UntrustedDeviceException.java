package com.example.mfa.backup;

import com.example.mfa.common.ApiException;
import org.springframework.http.HttpStatus;

public class UntrustedDeviceException extends ApiException {

    private static final String MESSAGE = "Trusted device required";

    public UntrustedDeviceException() {
        super(HttpStatus.FORBIDDEN, "UNTRUSTED_DEVICE", MESSAGE);
    }
}
