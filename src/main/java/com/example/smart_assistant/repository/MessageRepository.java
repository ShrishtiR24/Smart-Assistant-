package com.example.smart_assistant.repository;



import com.example.smart_assistant.entity.Message;
import com.example.smart_assistant.entity.Conversation;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MessageRepository extends JpaRepository<Message, Long> {

    List<Message> findByConversationOrderByCreatedAtAsc(Conversation conversation);
    Page<Message> findByConversationOrderByCreatedAtAsc(
            Conversation conversation,
            Pageable pageable
    );

    Page<Message> findByConversationAndContentContainingIgnoreCase(
            Conversation conversation,
            String keyword,
            Pageable pageable
    );


    void deleteByConversation(Conversation conversation);

}