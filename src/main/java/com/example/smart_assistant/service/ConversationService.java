package com.example.smart_assistant.service;

import com.example.smart_assistant.dto.ConversationResponse;
import com.example.smart_assistant.entity.Conversation;
import com.example.smart_assistant.exception.ConversationNotFoundException;
import com.example.smart_assistant.exception.DuplicateConversationException;
import com.example.smart_assistant.repository.ConversationRepository;
import org.springframework.stereotype.Service;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;

@Service
public class ConversationService {

    private final ConversationRepository conversationRepository;

    public ConversationService(ConversationRepository conversationRepository) {
        this.conversationRepository = conversationRepository;
    }

    public Conversation createConversation(String conversationId) {

        if (conversationRepository.findByConversationId(conversationId).isPresent()) {
            throw new DuplicateConversationException(
                    "Conversation ID already exists: " + conversationId
            );
        }

        Conversation conversation = new Conversation();
        conversation.setConversationId(conversationId);

        return conversationRepository.save(conversation);
    }

    public Optional<Conversation> getConversation(String conversationId) {
        return conversationRepository.findByConversationId(conversationId);
    }

    public void deleteConversation(String conversationId) {

        Conversation conversation = conversationRepository
                .findByConversationId(conversationId)
                .orElseThrow(() -> new ConversationNotFoundException("Conversation not found"));

        conversationRepository.delete(conversation);
    }

    public List<ConversationResponse> getAllConversations() {

        return conversationRepository.findAll()
                .stream()
                .map(conversation -> new ConversationResponse(
                        conversation.getId(),
                        conversation.getConversationId(),
                        conversation.getCreatedAt()
                ))
                .toList();
    }
    public Page<ConversationResponse> getAllConversations(Pageable pageable) {

        return conversationRepository.findAll(pageable)
                .map(conversation -> new ConversationResponse(
                        conversation.getId(),
                        conversation.getConversationId(),
                        conversation.getCreatedAt()
                ));
    }
}