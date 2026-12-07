package com.example.smart_assistant.service;


import com.example.smart_assistant.dto.TopicResponse;
import jakarta.validation.ConstraintViolation;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.ai.session.SessionService;
import org.springframework.ai.session.advisor.SessionAdvisors;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import jakarta.validation.Validator;

import java.util.Map;
import java.util.Set;

@Service
public class AiService {

    private final ChatClient chatClient;
    private final Validator validator;
    private final SessionService sessionService;

    public AiService(ChatClient.Builder builder, Validator validator, SessionService sessionService) {
        this.sessionService = sessionService;


        this.chatClient = builder
                .defaultAdvisors(
                        SessionAdvisors.builder(sessionService).build()
                )
                .build();

        this.validator = validator;
    }


    public Flux<String> streamChat(String message, String mode) {

        String systemPrompt = getSystemPrompt(mode);

        PromptTemplate promptTemplate = new PromptTemplate(
                "Explain {topic} in simple language with one example."
        );

        String userPrompt = promptTemplate.render(
                Map.of("topic", message)
        );

        return chatClient.prompt()
                .system(systemPrompt)
                .user(userPrompt)
                .stream()
                .content();
    }
    public String testRawResponse(String message) {

        return chatClient.prompt()
                .system("""
                    Return ONLY a valid JSON object.
                    Use these fields:
                    topic, definition, features, difficulty.
                    Do not return null values.
                    """)
                .user(message)
                .call()
                .content();
    }

    public TopicResponse getStructuredResponse(String message) {

        TopicResponse response = chatClient.prompt()
                .system("""
                        You are a Java programming tutor.
                        Return ONLY valid JSON.
                        Use exactly these fields:
                        topic, definition, features, difficulty.
                        Never return null or empty values.
                        """)
                .user(message)
                .call()
                .entity(TopicResponse.class, spec ->
                        spec.useProviderStructuredOutput());

        Set<ConstraintViolation<TopicResponse>> violations =
                validator.validate(response);

        if (violations.isEmpty()) {
            return response;
        }
        throw new IllegalArgumentException("AI returned an invalid response");

    }

    public String chatWithMemory(
            String message,
            String mode,
            String conversationId) {

        return chatClient.prompt()
                .system(getSystemPrompt(mode))
                .user(message)
                .advisors(SessionAdvisors.session(conversationId))
                .call()
                .content();
    }

    public void clearConversation(String conversationId) {

        sessionService.delete(conversationId);
    }

    private String getSystemPrompt(String mode) {

        return switch (mode.toLowerCase()) {

            case "java" ->
                    "You are a Java tutor. Reply in one short sentence.";

            case "interview" ->
                    "You are a Java interviewer. Reply in one short sentence.";

            case "general" ->
                    "You are a helpful general assistant. Reply briefly.";

            default ->
                    throw new IllegalArgumentException(
                            "Invalid mode. Use java, interview or general."
                    );
        };
    }
}
