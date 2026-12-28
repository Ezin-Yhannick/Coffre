package com.example.mfa.backup;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.UNAUTHORIZED)
public class InvalidBackupCodeException extends RuntimeException {

    private static final String MESSAGE = "Invalid backup code";

    public InvalidBackupCodeException() {
        super(MESSAGE);
    }
}
