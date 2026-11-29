package com.example.mfa.qr;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.BAD_REQUEST)
public class InvalidQrChallengeException extends RuntimeException {

    public InvalidQrChallengeException(String message) {
        super(message);
    }
}
