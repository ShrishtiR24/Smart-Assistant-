
package com.example.smart_assistant.controller;

import com.example.smart_assistant.dto.*;
import com.example.smart_assistant.entity.Conversation;
import com.example.smart_assistant.service.ConversationService;
import com.example.smart_assistant.service.MessageService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.*;

import java.util.List;
@CrossOrigin(origins = "http://localhost:5173")
@RestController
@RequestMapping("/api/persistent-chat")
public class PersistentChatController {

    private final ConversationService conversationService;
    private final MessageService messageService;

    public PersistentChatController(
            ConversationService conversationService,
            MessageService messageService) {

        this.conversationService = conversationService;
        this.messageService = messageService;
    }

    @PostMapping("/conversations/{conversationId}")
    public ApiResponse<ConversationResponse> createConversation(
            @PathVariable String conversationId) {

        Conversation conversation =
                conversationService.createConversation(conversationId);

        ConversationResponse response = new ConversationResponse(
                conversation.getId(),
                conversation.getConversationId(),
                conversation.getCreatedAt()
        );

        return new ApiResponse<>(
                true,
                "Conversation created successfully",
                response
        );
    }

    @PostMapping("/conversations/{conversationId}/messages")
    public ApiResponse<MessageResponse> saveMessage(
            @PathVariable String conversationId,
            @Valid @RequestBody MessageRequest request) {

        MessageResponse response = messageService.saveMessage(
                conversationId,
                request.role(),
                request.content()
        );

        return new ApiResponse<>(
                true,
                "Message saved successfully",
                response
        );
    }

    @GetMapping("/conversations/{conversationId}/messages")
    public ApiResponse<List<MessageResponse>> getChatHistory(
            @PathVariable String conversationId) {

        List<MessageResponse> messages =
                messageService.getChatHistory(conversationId);

        return new ApiResponse<>(
                true,
                "Chat history fetched successfully",
                messages
        );
    }

    @DeleteMapping("/conversations/{conversationId}")
    public ApiResponse<Void> deleteConversation(
            @PathVariable String conversationId) {

        conversationService.deleteConversation(conversationId);

        return new ApiResponse<>(
                true,
                "Conversation and its messages deleted successfully",
                null
        );
    }

    @GetMapping("/conversations")
    public ApiResponse<List<ConversationResponse>> getAllConversations() {

        List<ConversationResponse> conversations =
                conversationService.getAllConversations();

        return new ApiResponse<>(
                true,
                "Conversations fetched successfully",
                conversations
        );
    }

    @GetMapping("/conversations/page")
    public ApiResponse<Page<ConversationResponse>> getPaginatedConversations(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "5") int size) {

        if (page < 0 || size < 1 || size > 100) {
            throw new IllegalArgumentException(
                    "Page must be non-negative and size must be between 1 and 100"
            );
        }

        PageRequest pageable = PageRequest.of(
                page,
                size,
                Sort.by("createdAt").descending()
        );

        Page<ConversationResponse> conversations =
                conversationService.getAllConversations(pageable);

        return new ApiResponse<>(
                true,
                "Conversations fetched successfully",
                conversations
        );
    }

    @GetMapping("/conversations/{conversationId}/messages/page")
    public ApiResponse<Page<MessageResponse>> getPaginatedChatHistory(
            @PathVariable String conversationId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {

        if (page < 0 || size < 1 || size > 100) {
            throw new IllegalArgumentException(
                    "Page must be non-negative and size must be between 1 and 100"
            );
        }

        Page<MessageResponse> messages =
                messageService.getPaginatedChatHistory(
                        conversationId,
                        PageRequest.of(page, size)
                );

        return new ApiResponse<>(
                true,
                "Chat history fetched successfully",
                messages
        );
    }

    @GetMapping("/conversations/{conversationId}/messages/search")
    public ApiResponse<Page<MessageResponse>> searchMessages(
            @PathVariable String conversationId,
            @RequestParam String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {

        if (keyword == null || keyword.isBlank()) {
            throw new IllegalArgumentException("Search keyword cannot be empty");
        }

        if (page < 0 || size < 1 || size > 100) {
            throw new IllegalArgumentException(
                    "Page must be non-negative and size must be between 1 and 100"
            );
        }

        Page<MessageResponse> messages = messageService.searchMessages(
                conversationId,
                keyword,
                PageRequest.of(page, size)
        );

        return new ApiResponse<>(
                true,
                "Messages searched successfully",
                messages
        );
    }

    @PutMapping("/messages/{messageId}")
    public ApiResponse<MessageResponse> updateMessage(
            @PathVariable Long messageId,
            @Valid @RequestBody UpdateMessageRequest request) {

        MessageResponse response = messageService.updateMessage(
                messageId,
                request.content()
        );

        return new ApiResponse<>(
                true,
                "Message updated successfully",
                response
        );
    }
    @DeleteMapping("/messages/{messageId}")
    public ApiResponse<Void> deleteMessage(
            @PathVariable Long messageId) {

        messageService.deleteMessage(messageId);

        return new ApiResponse<>(
                true,
                "Message deleted successfully",
                null
        );
    }

    // NEW: Clear complete chat history
    @DeleteMapping("/conversations/{conversationId}/messages")
    public ApiResponse<Void> clearChatHistory(
            @PathVariable String conversationId) {

        messageService.clearChatHistory(conversationId);

        return new ApiResponse<>(
                true,
                "Chat history cleared successfully",
                null
        );
    }
}
