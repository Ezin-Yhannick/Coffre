package com.example.mfa.qr;

import com.example.mfa.common.ApiException;
import org.springframework.http.HttpStatus;

public class UntrustedApproverException extends ApiException {

    public UntrustedApproverException(String message) {
        super(HttpStatus.FORBIDDEN, "UNTRUSTED_APPROVER", message);
    }
}
