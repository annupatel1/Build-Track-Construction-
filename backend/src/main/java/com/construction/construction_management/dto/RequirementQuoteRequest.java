package com.construction.construction_management.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
public class RequirementQuoteRequest {

    @NotNull(message = "Quote amount is required")
    @DecimalMin(value = "1.0", message = "Quote amount must be greater than 0")
    BigDecimal amount;

    @NotNull(message = "Duration is required")
    @Min(value = 1, message = "Duration must be at least 1 day")
    Integer durationDays;

    @Size(max = 1000, message = "Note is too long")
    String note;
}
