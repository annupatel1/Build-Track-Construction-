package com.construction.construction_management.dto;

import com.construction.construction_management.entity.ContractorService;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.List;

@Getter
@Setter
public class ContractorProfileRequest {

    @NotBlank(message = "City is required")
    @Size(max = 100, message = "City is too long")
    String city;

    @Size(max = 100, message = "Area is too long")
    String area;

    @Pattern(regexp = "^$|^[1-9]\\d{5}$", message = "Enter a valid 6-digit pincode")
    String pincode;

    @NotNull(message = "Experience is required")
    @Min(value = 0, message = "Experience cannot be negative")
    @Max(value = 70, message = "Experience must be 70 years or less")
    Integer experienceYears;

    @NotNull(message = "Rate per sq ft is required")
    @DecimalMin(value = "0.0", message = "Rate cannot be negative")
    BigDecimal ratePerSqFt;

    @Size(max = 255, message = "Bio is too long")
    String bio;

    List<ContractorService> services;

    @Min(value = 0, message = "Team size cannot be negative")
    Integer teamSize;

    @Min(value = 0, message = "Completed projects cannot be negative")
    Integer completedProjects;

    @NotNull(message = "Availability is required")
    Boolean available;
}
