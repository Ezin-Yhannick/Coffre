package com.example.mfa.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record OtpRequest(
        @NotBlank
        @Pattern(regexp = "^\\d{6}$", message = "Le code doit contenir exactement 6 chiffres")
        String code
) {
}
