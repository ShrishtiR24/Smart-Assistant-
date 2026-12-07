package com.example.smart_assistant.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import com.example.smart_assistant.enums.MessageRole;

public record MessageRequest(

        @NotNull
        MessageRole role,

        @NotBlank
        String content

) {}