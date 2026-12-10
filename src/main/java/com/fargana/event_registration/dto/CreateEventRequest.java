package com.fargana.event_registration.dto;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.time.LocalDateTime;

public record CreateEventRequest(
        @NotBlank String name,
        @NotNull @Future LocalDateTime date,
        @NotNull @Positive Integer capacity) {}