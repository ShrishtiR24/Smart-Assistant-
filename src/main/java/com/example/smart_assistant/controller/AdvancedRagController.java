
package com.example.smart_assistant.controller;

import com.example.smart_assistant.service.AdvancedRagService;
import com.example.smart_assistant.service.MessageService;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;

import java.util.Map;
@CrossOrigin(origins = "http://localhost:5173")
@RestController
@RequestMapping("/api/advanced-rag")
public class AdvancedRagController {

    private final AdvancedRagService advancedRagService;
    private final MessageService messageService;

    public AdvancedRagController(
            AdvancedRagService advancedRagService, MessageService messageService) {
        this.advancedRagService = advancedRagService;
        this.messageService = messageService;
    }

    // Normal RAG response
    @GetMapping("/ask")
    public Map<String, Object> ask(
            @RequestParam String conversationId,
            @RequestParam String question) {

        return advancedRagService.ask(
                conversationId, question);
    }

    // Streaming RAG response
    @GetMapping(
            value = "/stream",
            produces = MediaType.TEXT_EVENT_STREAM_VALUE
    )
    public Flux<String> stream(
            @RequestParam String conversationId,
            @RequestParam String question) {

        return advancedRagService.streamAsk(
                conversationId, question);
    }

    @GetMapping("/history")
    public Map<String, Object> getConversationHistory(
            @RequestParam String conversationId) {

        var messages = messageService.getChatHistory(conversationId);

        return Map.of(
                "conversationId", conversationId,
                "totalMessages", messages.size(),
                "messages", messages
        );
    }

}
