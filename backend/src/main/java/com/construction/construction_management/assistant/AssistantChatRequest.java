package com.construction.construction_management.assistant;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

public record AssistantChatRequest(
        @NotBlank(message = "Please type a question")
        @Size(max = 800, message = "Question must be 800 characters or fewer")
        String message,
        @Size(max = 8, message = "Too many messages in conversation history")
        List<@Valid AssistantMessage> history,
        @Size(max = 5, message = "Invalid language")
        String language
) {}
