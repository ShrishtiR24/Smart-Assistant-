package com.example.smart_assistant.controller;

import com.example.smart_assistant.dto.MessageResponse;
import com.example.smart_assistant.dto.TopicResponse;
import com.example.smart_assistant.entity.Conversation;
import com.example.smart_assistant.enums.MessageRole;
import com.example.smart_assistant.service.AiService;
import com.example.smart_assistant.service.ConversationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;
import com.example.smart_assistant.service.MessageService;

import java.util.List;

@RestController
@RequestMapping("/api/ai")
public class AiController {

    private final AiService aiService;
    private final MessageService messageService;

    public AiController(AiService aiService, MessageService messageService) {
        this.aiService = aiService;
        this.messageService = messageService;
    }
//
//    @GetMapping("/chat")
//    public String chat(@RequestParam String message) {
//        return aiService.chat(message);
//    }

//    @GetMapping("/chat")
//    public String chat(
//            @RequestParam String message,
//            @RequestParam String mode) {
//
//        return aiService.chat(message, mode);
//    }

    @GetMapping(
            value = "/chat/stream",
            produces = MediaType.TEXT_EVENT_STREAM_VALUE
    )
    public Flux<String> streamChat(
            @RequestParam String message,
            @RequestParam String mode) {

        return aiService.streamChat(message, mode);
    }

    @GetMapping("/structured")
    public TopicResponse getStructuredResponse(
            @RequestParam String message) {

        return aiService.getStructuredResponse(message);
    }

    @GetMapping("/raw")
    public String testRawResponse(@RequestParam String message) {
        return aiService.testRawResponse(message);
    }


    @GetMapping("/chat/memory")
    public String chatWithMemory(
            @RequestParam String message,
            @RequestParam String mode,
            @RequestParam String conversationId) {

        return aiService.chatWithMemory(
                message,
                mode,
                conversationId
        );
    }

    @DeleteMapping("/chat/memory/{conversationId}")
    public String clearConversation(
            @PathVariable String conversationId) {

        aiService.clearConversation(conversationId);

        return "Conversation cleared successfully!";
    }


    @Autowired
    private ConversationService conversationService;

    @PostMapping("/conversation/{conversationId}")
    public Conversation createConversation(@PathVariable String conversationId) {
        return conversationService.createConversation(conversationId);
    }

    @PostMapping("/message/{conversationId}")
    public MessageResponse saveMessage(
            @PathVariable String conversationId,
            @RequestParam String role,
            @RequestParam String content) {


        return messageService.saveMessage(conversationId, MessageRole.valueOf(role), content);
    }

    @GetMapping("/conversation/{conversationId}/messages")
    public List<MessageResponse> getChatHistory(
            @PathVariable String conversationId) {

        return messageService.getChatHistory(conversationId);
    }
}