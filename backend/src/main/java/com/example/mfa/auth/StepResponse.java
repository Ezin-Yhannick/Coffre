package com.example.mfa.auth;

public record StepResponse(String stepToken, Step nextStep) {}
