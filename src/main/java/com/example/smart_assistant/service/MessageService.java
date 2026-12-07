
package com.example.smart_assistant.service;

import com.example.smart_assistant.dto.MessageResponse;
import com.example.smart_assistant.entity.Conversation;
import com.example.smart_assistant.entity.Message;
import com.example.smart_assistant.enums.MessageRole;
import com.example.smart_assistant.exception.ConversationNotFoundException;
import com.example.smart_assistant.exception.MessageNotFoundException;
import com.example.smart_assistant.repository.ConversationRepository;
import com.example.smart_assistant.repository.MessageRepository;
import jakarta.transaction.Transactional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class MessageService {

    private final MessageRepository messageRepository;
    private final ConversationRepository conversationRepository;

    public MessageService(
            MessageRepository messageRepository,
            ConversationRepository conversationRepository) {

        this.messageRepository = messageRepository;
        this.conversationRepository = conversationRepository;
    }

    public MessageResponse saveMessage(String conversationId, MessageRole role, String content) {

        Conversation conversation = conversationRepository
                .findByConversationId(conversationId)
                .orElseThrow(() -> new ConversationNotFoundException("Conversation not found"));

        Message message = new Message();
        message.setConversation(conversation);
        message.setRole(role.name());
        message.setContent(content);

        Message savedMessage = messageRepository.save(message);

        return new MessageResponse(
                savedMessage.getId(),
                savedMessage.getRole(),
                savedMessage.getContent(),
                savedMessage.getCreatedAt()
        );
    }

    public List<MessageResponse> getChatHistory(String conversationId) {

        Conversation conversation = conversationRepository
                .findByConversationId(conversationId)
                .orElseThrow(() -> new ConversationNotFoundException("Conversation not found"));

        return messageRepository
                .findByConversationOrderByCreatedAtAsc(conversation)
                .stream()
                .map(message -> new MessageResponse(
                        message.getId(),
                        message.getRole(),
                        message.getContent(),
                        message.getCreatedAt()
                ))
                .toList();
    }

    public Page<MessageResponse> getPaginatedChatHistory(
            String conversationId,
            Pageable pageable) {

        Conversation conversation = conversationRepository
                .findByConversationId(conversationId)
                .orElseThrow(() ->
                        new ConversationNotFoundException("Conversation not found"));

        return messageRepository
                .findByConversationOrderByCreatedAtAsc(conversation, pageable)
                .map(message -> new MessageResponse(
                        message.getId(),
                        message.getRole(),
                        message.getContent(),
                        message.getCreatedAt()
                ));
    }

    public Page<MessageResponse> searchMessages(
            String conversationId,
            String keyword,
            Pageable pageable) {

        Conversation conversation = conversationRepository
                .findByConversationId(conversationId)
                .orElseThrow(() ->
                        new ConversationNotFoundException("Conversation not found"));

        return messageRepository
                .findByConversationAndContentContainingIgnoreCase(
                        conversation, keyword, pageable)
                .map(message -> new MessageResponse(
                        message.getId(),
                        message.getRole(),
                        message.getContent(),
                        message.getCreatedAt()
                ));
    }

    public MessageResponse updateMessage(Long messageId, String content) {

        Message message = messageRepository.findById(messageId)
                .orElseThrow(() ->
                        new MessageNotFoundException("Message not found"));

        message.setContent(content);

        Message updatedMessage = messageRepository.save(message);

        return new MessageResponse(
                updatedMessage.getId(),
                updatedMessage.getRole(),
                updatedMessage.getContent(),
                updatedMessage.getCreatedAt()
        );
    }

    public void deleteMessage(Long messageId) {

        Message message = messageRepository.findById(messageId)
                .orElseThrow(() ->
                        new MessageNotFoundException("Message not found"));

        messageRepository.delete(message);
    }
    @Transactional
    public void clearChatHistory(String conversationId) {

        Conversation conversation = conversationRepository
                .findByConversationId(conversationId)
                .orElseThrow(() ->
                        new ConversationNotFoundException("Conversation not found"));

        messageRepository.deleteByConversation(conversation);
    }
}
