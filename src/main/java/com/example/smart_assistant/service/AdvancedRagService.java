
package com.example.smart_assistant.service;

import com.example.smart_assistant.entity.Conversation;
import com.example.smart_assistant.entity.Message;
import com.example.smart_assistant.repository.ConversationRepository;
import com.example.smart_assistant.repository.MessageRepository;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.document.Document;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class AdvancedRagService {

    private final ChatClient chatClient;
    private final QdrantSearchService searchService;
    private final ConversationRepository conversationRepository;
    private final MessageRepository messageRepository;

    public AdvancedRagService(
            ChatClient.Builder builder,
            QdrantSearchService searchService,
            ConversationRepository conversationRepository,
            MessageRepository messageRepository) {

        this.chatClient = builder.build();
        this.searchService = searchService;
        this.conversationRepository = conversationRepository;
        this.messageRepository = messageRepository;
    }

    // Main conversation-based RAG method
    public Map<String, Object> ask(
            String conversationId,
            String question) {

        validateQuestion(question);
        validateConversationId(conversationId);

        Conversation conversation = conversationRepository
                .findByConversationId(conversationId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Conversation not found"));

        // 1. Retrieve previous conversation history
        List<Message> history =
                messageRepository.findByConversationOrderByCreatedAtAsc(
                        conversation);

        String historyContext = buildHistory(history);

        // 2. Rewrite the question
        String rewrittenQuery = rewriteQuery(
                question, historyContext);

        // 3. Retrieve relevant PDF chunks
        List<Document> documents =
                searchService.search(rewrittenQuery);

        if (documents.isEmpty()) {
            throw new IllegalArgumentException(
                    "No relevant PDF information found");
        }

        // 4. Rerank retrieved chunks
        List<Document> rankedDocuments =
                rerankDocuments(question, documents);

        // 5. Build context and source information
        StringBuilder context = new StringBuilder();
        List<Map<String, Object>> sources = new ArrayList<>();

        int index = 1;

        for (Document document : rankedDocuments) {

            Map<String, Object> metadata = document.getMetadata();

            String filename = String.valueOf(
                    metadata.getOrDefault("filename", "Unknown"));

            String chunkIndex = String.valueOf(
                    metadata.getOrDefault("chunkIndex", "Unknown"));

            context.append("[S")
                    .append(index)
                    .append("] Filename: ")
                    .append(filename)
                    .append(", Chunk: ")
                    .append(chunkIndex)
                    .append("\n")
                    .append(document.getText())
                    .append("\n\n");

            Map<String, Object> source = new LinkedHashMap<>();
            source.put("sourceId", "S" + index);
            source.put("filename", filename);
            source.put("chunkIndex", chunkIndex);

            sources.add(source);
            index++;
        }

        // 6. Generate answer
        String answer = chatClient.prompt()
                .system("""
                        You are a helpful document-based assistant.

                        Answer using the supplied PDF context and
                        conversation history.

                        Rules:
                        1. Prefer information from the PDF context.
                        2. Do not invent facts.
                        3. If the answer is not in the context,
                           clearly say that the documents do not
                           contain the required information.
                        4. Add citations such as [S1] or [S2]
                           after the relevant statements.
                        5. Use conversation history to understand
                           follow-up questions.
                        6. Give a clear and useful answer.
                        """)
                .user("""
                        Conversation history:
                        %s

                        PDF context:
                        %s

                        Current question:
                        %s
                        """.formatted(
                        historyContext,
                        context,
                        question))
                .call()
                .content();

        if (answer == null || answer.isBlank()) {
            throw new IllegalStateException(
                    "AI could not generate an answer");
        }

        // 7. Save user question and AI response in MySQL
        Message userMessage = new Message();
        userMessage.setConversation(conversation);
        userMessage.setRole("USER");
        userMessage.setContent(question);

        Message assistantMessage = new Message();
        assistantMessage.setConversation(conversation);
        assistantMessage.setRole("ASSISTANT");
        assistantMessage.setContent(answer);

        messageRepository.save(userMessage);
        messageRepository.save(assistantMessage);

        // 8. Return answer and citations
        Map<String, Object> response = new LinkedHashMap<>();

        response.put("conversationId", conversationId);
        response.put("question", question);
        response.put("rewrittenQuery", rewrittenQuery);
        response.put("answer", answer);
        response.put("sources", sources);

        return response;
    }

    // Query rewriting
    private String rewriteQuery(
            String question,
            String history) {

        if (history.isBlank()) {
            return question;
        }

        String rewritten = chatClient.prompt()
                .system("""
                        Rewrite the user's question into a standalone
                        search query for searching PDF documents.

                        Use conversation history to resolve references
                        such as "it", "that", "this", and "those".

                        Return only the rewritten query.
                        Do not answer the question.
                        """)
                .user("""
                        Conversation history:
                        %s

                        Current question:
                        %s
                        """.formatted(history, question))
                .call()
                .content();

        return rewritten == null || rewritten.isBlank()
                ? question
                : rewritten.trim();
    }

    // LLM-based reranking
    private List<Document> rerankDocuments(
            String question,
            List<Document> documents) {

        if (documents.size() <= 1) {
            return documents;
        }

        StringBuilder candidates = new StringBuilder();

        for (int i = 0; i < documents.size(); i++) {
            candidates.append(i + 1)
                    .append(". ")
                    .append(documents.get(i).getText())
                    .append("\n\n");
        }

        try {
            String ranking = chatClient.prompt()
                    .system("""
                            You are a document retrieval reranker.

                            Rank the document passages by relevance
                            to the user's question.

                            Return ONLY document numbers separated
                            by commas, from most relevant to least
                            relevant.

                            Include every document number exactly once.
                            Do not explain your answer.
                            """)
                    .user("""
                            Question:
                            %s

                            Documents:
                            %s
                            """.formatted(question, candidates))
                    .call()
                    .content();

            List<Document> ranked = new ArrayList<>();

            if (ranking != null) {
                Matcher matcher = Pattern.compile("\\d+")
                        .matcher(ranking);

                while (matcher.find()) {
                    int number = Integer.parseInt(matcher.group());

                    if (number >= 1
                            && number <= documents.size()) {

                        Document document = documents.get(number - 1);

                        if (!ranked.contains(document)) {
                            ranked.add(document);
                        }
                    }
                }
            }

            for (Document document : documents) {
                if (!ranked.contains(document)) {
                    ranked.add(document);
                }
            }

            return ranked;

        } catch (Exception exception) {
            // If reranking fails, retain original retrieval order
            return documents;
        }
    }

    private String buildHistory(List<Message> messages) {

        if (messages.isEmpty()) {
            return "";
        }

        StringBuilder history = new StringBuilder();

        // Use only the latest 10 messages
        int start = Math.max(0, messages.size() - 10);

        for (int i = start; i < messages.size(); i++) {

            Message message = messages.get(i);

            history.append(message.getRole())
                    .append(": ")
                    .append(message.getContent())
                    .append("\n");
        }

        return history.toString();
    }

    private void validateQuestion(String question) {

        if (question == null || question.isBlank()) {
            throw new IllegalArgumentException(
                    "Question cannot be empty");
        }

        if (question.length() > 5000) {
            throw new IllegalArgumentException(
                    "Question cannot exceed 5000 characters");
        }
    }

    private void validateConversationId(String conversationId) {

        if (conversationId == null || conversationId.isBlank()) {
            throw new IllegalArgumentException(
                    "Conversation ID is required");
        }
    }


    public Flux<String> streamAsk(
            String conversationId,
            String question) {

        validateQuestion(question);
        validateConversationId(conversationId);

        Conversation conversation = conversationRepository
                .findByConversationId(conversationId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Conversation not found"));

        List<Message> history =
                messageRepository.findByConversationOrderByCreatedAtAsc(
                        conversation);

        String historyContext = buildHistory(history);

        String rewrittenQuery = rewriteQuery(question, historyContext);

        List<Document> documents = searchService.search(rewrittenQuery);

        if (documents.isEmpty()) {
            return Flux.error(new IllegalArgumentException(
                    "No relevant PDF information found"));
        }

        List<Document> rankedDocuments =
                rerankDocuments(question, documents);

        StringBuilder context = new StringBuilder();

        int index = 1;

        for (Document document : rankedDocuments) {

            Map<String, Object> metadata = document.getMetadata();

            context.append("[S")
                    .append(index++)
                    .append("] Filename: ")
                    .append(metadata.getOrDefault("filename", "Unknown"))
                    .append(", Chunk: ")
                    .append(metadata.getOrDefault("chunkIndex", "Unknown"))
                    .append("\n")
                    .append(document.getText())
                    .append("\n\n");
        }

        StringBuilder completeAnswer = new StringBuilder();

        return chatClient.prompt()
                .system("""
                    You are a helpful document-based assistant.

                    Answer using the supplied PDF context and
                    conversation history.

                    Do not invent facts.
                    If information is unavailable, say so.
                    Add citations such as [S1] or [S2].
                    Use conversation history for follow-up questions.
                    """)
                .user("""
                    Conversation history:
                    %s

                    PDF context:
                    %s

                    Current question:
                    %s
                    """.formatted(historyContext, context, question))
                .stream()
                .content()
                .doOnNext(completeAnswer::append)
                .doOnComplete(() -> {
                    saveConversationMessages(
                            conversation, question, completeAnswer.toString());
                });
    }

    private void saveConversationMessages(
            Conversation conversation,
            String question,
            String answer) {

        Message userMessage = new Message();
        userMessage.setConversation(conversation);
        userMessage.setRole("USER");
        userMessage.setContent(question);

        Message assistantMessage = new Message();
        assistantMessage.setConversation(conversation);
        assistantMessage.setRole("ASSISTANT");
        assistantMessage.setContent(answer);

        messageRepository.save(userMessage);
        messageRepository.save(assistantMessage);
    }

}
