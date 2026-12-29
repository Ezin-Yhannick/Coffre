package com.example.mfa.user;

import com.example.mfa.common.ApiException;
import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;

public final class PasswordPolicy {

    private static final Pattern POLICY =
            Pattern.compile("^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[^A-Za-z0-9]).{12,128}$");

    private PasswordPolicy() {}

    public static void requireStrong(String password) {
        if (!POLICY.matcher(password).matches()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "WEAK_PASSWORD",
                    "Le mot de passe doit contenir 12 caractères minimum, avec majuscule, minuscule, chiffre et symbole.");
        }
    }
}