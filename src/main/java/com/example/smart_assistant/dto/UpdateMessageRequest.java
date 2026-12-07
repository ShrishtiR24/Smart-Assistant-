
package com.example.smart_assistant.dto;

import jakarta.validation.constraints.NotBlank;

public record UpdateMessageRequest(
        @NotBlank(message = "Message content cannot be empty")
        String content
) {}
