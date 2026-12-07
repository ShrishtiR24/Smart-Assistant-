
package com.example.smart_assistant.service;

import org.springframework.ai.document.Document;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class RagService {

    private final QdrantSearchService qdrantSearchService;
    private final ChatClient chatClient;

    public RagService(
            QdrantSearchService qdrantSearchService,
            ChatClient.Builder chatClientBuilder) {

        this.qdrantSearchService = qdrantSearchService;
        this.chatClient = chatClientBuilder.build();
    }

    public String askQuestion(String question) {

        // 1. Retrieve relevant chunks
        List<Document> documents =
                qdrantSearchService.search(question);

        if (documents.isEmpty()) {
            return "Information not found in the document.";
        }

        // 2. Build context from retrieved chunks
        String context = documents.stream()
                .map(Document::getText)
                .collect(Collectors.joining("\n\n"));

        // 3. Generate answer using LLM
        return chatClient.prompt()
                .system("""
    You are an AI assistant that answers questions using
    the provided document context.

    Instructions:
    1. Read the complete context carefully.
    2. Find information relevant to the question.
    3. Answer in simple and clear language.
    4. Combine information from multiple chunks if required.
    5. Do not reject information just because it is
       indirectly stated.
    6. Never invent facts.
    7. If the context genuinely does not contain the answer,
       respond with:
       Information not found in the document.
    """)
                .user("""
                        Context:
                        %s

                        Question:
                        %s
                        """.formatted(context, question))
                .call()
                .content();
    }

    public Map<String, Object> askQuestionWithSources(String question) {

        // 1. Retrieve relevant chunks
        List<Document> documents =
                qdrantSearchService.search(question);

        if (documents.isEmpty()) {
            return Map.of(
                    "question", question,
                    "answer", "Information not found in the document.",
                    "sources", List.of()
            );
        }

        // 2. Build context with page-level source information
        StringBuilder context = new StringBuilder();

        for (Document document : documents) {

            String filename = String.valueOf(
                    document.getMetadata().getOrDefault("filename", "Unknown")
            );

            String pageNumber = String.valueOf(
                    document.getMetadata().getOrDefault("pageNumber", "Unknown")
            );

            String chunkIndex = String.valueOf(
                    document.getMetadata().getOrDefault("chunkIndex", "Unknown")
            );

            context.append("[Source: ")
                    .append(filename)
                    .append(", Page: ")
                    .append(pageNumber)
                    .append(", Chunk: ")
                    .append(chunkIndex)
                    .append("]\n");

            context.append(document.getText())
                    .append("\n\n");
        }

        // 3. Generate answer
        String answer = chatClient.prompt()
                .system("""
                    You are an AI assistant that answers questions
                    using the provided document context.

                    Instructions:
                    1. Read the context carefully.
                    2. Answer in simple and clear language.
                    3. Never invent facts.
                    4. Cite supporting information using the exact
                       source filename and page number provided
                       in the context.
                    5. Use citation format:
                       [Source: filename, Page: number].
                    6. Never invent page numbers or sources.
                    7. If the answer is unavailable, respond:
                       Information not found in the document.
                    """)
                .user("""
                    Context:
                    %s

                    Question:
                    %s
                    """.formatted(context, question))
                .call()
                .content();

        // 4. Extract source details
        List<Map<String, Object>> sources = documents.stream()
                .map(document -> Map.<String, Object>of(
                        "filename", document.getMetadata()
                                .getOrDefault("filename", "Unknown"),
                        "pageNumber", document.getMetadata()
                                .getOrDefault("pageNumber", "Unknown"),
                        "chunkIndex", document.getMetadata()
                                .getOrDefault("chunkIndex", "Unknown")
                ))
                .toList();

        // 5. Return answer and sources
        return Map.of(
                "question", question,
                "answer", answer,
                "sources", sources
        );
    }



    public String askQuestionFromFile(String question, String filename) {

        List<Document> documents =
                qdrantSearchService.searchByFilename(question, filename);

        if (documents.isEmpty()) {
            return "Information not found in the selected document.";
        }

        String context = documents.stream()
                .map(Document::getText)
                .collect(Collectors.joining("\n\n"));

        return chatClient.prompt()
                .system("""
                    Answer questions using ONLY the provided document context.
                    Do not invent facts.
                    If the answer is unavailable, say:
                    Information not found in the selected document.
                    """)
                .user("""
                    Document context:
                    %s

                    Question:
                    %s
                    """.formatted(context, question))
                .call()
                .content();
    }

    public List<Document> searchByDocumentId(
            String query, String documentId) {

        return qdrantSearchService.searchByDocumentId(
                query, documentId
        );
    }

    public String askQuestionFromDocument(
            String question, String documentId) {

        List<Document> documents =
                qdrantSearchService.searchByDocumentId(
                        question, documentId
                );

        if (documents.isEmpty()) {
            return "Information not found in the document.";
        }

        String context = documents.stream()
                .map(Document::getText)
                .collect(java.util.stream.Collectors.joining("\n\n"));

        return chatClient.prompt()
                .system("""
                    You are an AI assistant that answers questions
                    using the provided document context.

                    Instructions:
                    1. Read the complete context carefully.
                    2. Find information relevant to the question.
                    3. Answer in simple and clear language.
                    4. Combine information from multiple chunks if required.
                    5. Never invent facts.
                    6. If the context genuinely does not contain
                       the answer, respond with:
                       Information not found in the document.
                    """)
                .user("""
                    Document Context:
                    %s

                    Question:
                    %s
                    """.formatted(context, question))
                .call()
                .content();
    }
}
