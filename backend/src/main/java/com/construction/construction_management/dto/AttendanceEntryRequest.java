package com.construction.construction_management.dto;

import com.construction.construction_management.entity.AttendanceStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
public class AttendanceEntryRequest {

    @NotNull(message = "Assignment is required")
    @Positive(message = "Assignment is required")
    Integer assignmentId;

    @NotNull(message = "Status is required")
    AttendanceStatus status;

    @PositiveOrZero(message = "Overtime hours cannot be negative")
    BigDecimal overtimeHours = BigDecimal.ZERO;
}
