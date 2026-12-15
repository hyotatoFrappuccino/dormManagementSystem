package com.studiop.dormmanagementsystem.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.time.LocalDate;

@Embeddable
public record FridgeWarning(
        @Column(name = "warning_date", nullable = false) LocalDate warningDate,
        @Column(nullable = false, length = 500) String memo
) {
}
