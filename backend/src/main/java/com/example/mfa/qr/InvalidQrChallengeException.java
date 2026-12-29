package com.example.mfa.qr;

import com.example.mfa.common.ApiException;
import org.springframework.http.HttpStatus;

public class InvalidQrChallengeException extends ApiException {

    public InvalidQrChallengeException(String message) {
        super(HttpStatus.BAD_REQUEST, "INVALID_QR_CHALLENGE", message);
    }
}
