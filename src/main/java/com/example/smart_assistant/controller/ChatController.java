
package com.example.smart_assistant.controller;

import com.example.smart_assistant.entity.Conversation;
import com.example.smart_assistant.service.ConversationService;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/conversations")
public class ChatController {

    private final ConversationService conversationService;

    public ChatController(ConversationService conversationService) {
        this.conversationService = conversationService;
    }

    @PostMapping
    public Map<String, Object> createConversation() {

        String conversationId = UUID.randomUUID().toString();

        Conversation conversation =
                conversationService.createConversation(conversationId);

        return Map.of(
                "conversationId", conversation.getConversationId(),
                "message", "Conversation created successfully"
        );
    }
}
