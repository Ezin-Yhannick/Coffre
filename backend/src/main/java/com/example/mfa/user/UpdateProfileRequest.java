package com.example.mfa.user;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UpdateProfileRequest(
        @NotBlank @Size(max = 100) String firstName,
        @NotBlank @Size(max = 100) String lastname,
        @Pattern(regexp = "^\\+?[0-9 ]{6,20}$", message = "Numéro de téléphone invalide") String phone
) {
}
