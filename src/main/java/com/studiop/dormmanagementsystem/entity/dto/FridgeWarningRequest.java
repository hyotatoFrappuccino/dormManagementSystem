package com.studiop.dormmanagementsystem.entity.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record FridgeWarningRequest(
        @NotNull LocalDate warningDate,
        @Size(max = 500) String memo
) {
}
