package com.construction.construction_management.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.util.List;

@Getter
@Setter
public class AttendanceBulkRequest {

    @NotNull(message = "Date is required")
    LocalDate date;

    @NotEmpty(message = "Select at least one worker to mark")
    List<@Valid AttendanceEntryRequest> entries;
}
