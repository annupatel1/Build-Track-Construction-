package com.construction.construction_management.assistant;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AssistantMessage(
        @NotBlank(message = "Message role is required")
        @Size(max = 20, message = "Message role is invalid")
        String role,
        @NotBlank(message = "Message content is required")
        @Size(max = 1500, message = "Message content is too long")
        String content
) {}
