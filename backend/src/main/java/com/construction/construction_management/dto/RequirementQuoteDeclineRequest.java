package com.construction.construction_management.dto;

import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RequirementQuoteDeclineRequest {
    @Size(max = 1000, message = "Note is too long")
    String note;
}
