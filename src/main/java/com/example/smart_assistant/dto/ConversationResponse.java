package com.example.smart_assistant.dto;

import java.time.LocalDateTime;

public record ConversationResponse(
        Long id,
        String conversationId,
        LocalDateTime createdAt
) {}