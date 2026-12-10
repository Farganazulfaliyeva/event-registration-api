package com.fargana.event_registration.dto;

import jakarta.validation.constraints.*;


public record RegistrationRequest(
        @NotBlank String name,
        @NotBlank @Email String email) {}