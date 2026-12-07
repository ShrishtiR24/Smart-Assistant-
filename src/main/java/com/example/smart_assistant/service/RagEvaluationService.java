
package com.example.smart_assistant.service;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.document.Document;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class RagEvaluationService {

    private final ChatClient chatClient;
    private final QdrantSearchService searchService;

    public RagEvaluationService(
            ChatClient.Builder builder,
            QdrantSearchService searchService) {

        this.chatClient = builder.build();
        this.searchService = searchService;
    }

    public Map<String, Object> evaluate(
            String question,
            String answer) {

        if (question == null || question.isBlank()) {
            throw new IllegalArgumentException(
                    "Question cannot be empty");
        }

        if (answer == null || answer.isBlank()) {
            throw new IllegalArgumentException(
                    "Answer cannot be empty");
        }

        List<Document> documents = searchService.search(question);

        StringBuilder context = new StringBuilder();

        for (Document document : documents) {
            context.append(document.getText()).append("\n\n");
        }

        String evaluation = chatClient.prompt()
                .system("""
                        You are an evaluator for a Retrieval Augmented
                        Generation system.

                        Evaluate the answer using the supplied context.

                        Give three scores from 1 to 5:
                        relevance: Does the answer address the question?
                        groundedness: Is the answer supported by context?
                        completeness: Does the answer cover the question?

                        Return exactly this format:
                        relevance: 4
                        groundedness: 5
                        completeness: 3

                        Do not add explanations.
                        """)
                .user("""
                        Question:
                        %s

                        Retrieved context:
                        %s

                        Generated answer:
                        %s
                        """.formatted(question, context, answer))
                .call()
                .content();

        int relevance = extractScore(evaluation, "relevance");
        int groundedness = extractScore(evaluation, "groundedness");
        int completeness = extractScore(evaluation, "completeness");

        double average = (relevance + groundedness + completeness) / 3.0;

        Map<String, Object> result = new LinkedHashMap<>();

        result.put("question", question);
        result.put("retrievedChunks", documents.size());
        result.put("relevance", relevance);
        result.put("groundedness", groundedness);
        result.put("completeness", completeness);
        result.put("averageScore", Math.round(average * 100.0) / 100.0);
        result.put("evaluationResponse", evaluation);

        return result;
    }

    private int extractScore(String response, String metric) {

        if (response == null) {
            throw new IllegalStateException(
                    "Evaluation response is empty");
        }

        Pattern pattern = Pattern.compile(
                "(?i)" + metric + "\\s*:\\s*([1-5])");

        Matcher matcher = pattern.matcher(response);

        if (!matcher.find()) {
            throw new IllegalStateException(
                    "Invalid evaluation score for " + metric);
        }

        return Integer.parseInt(matcher.group(1));
    }

    public Map<String, Object> verifyCitations(
            String answer,
            List<String> sourceIds) {

        if (answer == null || answer.isBlank()) {
            throw new IllegalArgumentException(
                    "Answer cannot be empty");
        }

        Set<String> validIds = new HashSet<>(sourceIds);
        Set<String> usedIds = new LinkedHashSet<>();

        Matcher matcher = Pattern.compile("\\[S(\\d+)]")
                .matcher(answer);

        while (matcher.find()) {
            usedIds.add("S" + matcher.group(1));
        }

        List<String> validCitations = new ArrayList<>();
        List<String> invalidCitations = new ArrayList<>();

        for (String id : usedIds) {
            if (validIds.contains(id)) {
                validCitations.add(id);
            } else {
                invalidCitations.add(id);
            }
        }

        Map<String, Object> result = new LinkedHashMap<>();

        result.put("usedCitations", usedIds);
        result.put("validCitations", validCitations);
        result.put("invalidCitations", invalidCitations);
        result.put("allCitationsValid", invalidCitations.isEmpty());

        return result;
    }
}
