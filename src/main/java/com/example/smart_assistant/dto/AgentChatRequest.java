package com.example.smart_assistant.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AgentChatRequest(
        @NotBlank(message = "Conversation ID is required")
        String conversationId,

        @NotBlank(message = "Question cannot be empty")
        @Size(max = 8000, message = "Question cannot exceed 8000 characters")
        String question,

        String documentId
) {
}
