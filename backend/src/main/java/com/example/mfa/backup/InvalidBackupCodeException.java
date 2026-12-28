package com.example.mfa.backup;

import com.example.mfa.common.ApiException;
import org.springframework.http.HttpStatus;

public class InvalidBackupCodeException extends ApiException {

    private static final String MESSAGE = "Invalid backup code";

    public InvalidBackupCodeException() {
        super(HttpStatus.UNAUTHORIZED, "INVALID_BACKUP_CODE", MESSAGE);
    }
}
