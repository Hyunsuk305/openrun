package com.openrun.event.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;

public record EventCreateRequest(
        @NotBlank String title,
        @Min(1) int capacity,
        @NotNull LocalDateTime openAt,
        LocalDateTime closeAt
) {
}
