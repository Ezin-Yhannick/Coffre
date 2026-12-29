package com.example.mfa.auth;

import jakarta.validation.constraints.Size;

public record DeviceInfo(
    @Size(max = 100) String brand,
    @Size(max = 100) String model,
    @Size(max = 50) String osVersion) {}
