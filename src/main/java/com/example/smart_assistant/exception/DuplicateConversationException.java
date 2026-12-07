package com.example.smart_assistant.exception;

public class DuplicateConversationException extends RuntimeException {

    public DuplicateConversationException(String message) {
        super(message);
    }
}