package com.example.smart_assistant.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.Validator;

import java.util.List;

public record TopicResponse(

        @NotBlank
        String topic,

        @NotNull
        @NotBlank
        String definition,

        @NotEmpty
        List<String> features,

        @NotBlank
        String difficulty

) {
}