package com.construction.construction_management.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
public class RequirementInviteRequest {

    @NotEmpty(message = "Choose at least one contractor")
    List<Integer> contractorIds;

    @Size(max = 1000, message = "Message is too long")
    String message;
}
