package com.example.smart_assistant.dto;

public record ApiResponse<T>(
        boolean success,
        String message,
        T data
) {}