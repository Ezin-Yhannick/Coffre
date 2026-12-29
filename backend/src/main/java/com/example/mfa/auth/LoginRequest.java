package com.example.mfa.auth;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record LoginRequest(
    @NotBlank String email,
    @NotBlank String password,
    @NotNull @Valid DeviceInfo device,
    UUID deviceId) {}
