
package com.example.smart_assistant.controller;

import com.example.smart_assistant.service.RagEvaluationService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/rag/evaluation")
public class RagEvaluationController {

    private final RagEvaluationService evaluationService;

    public RagEvaluationController(
            RagEvaluationService evaluationService) {
        this.evaluationService = evaluationService;
    }

    public record EvaluationRequest(
            String question,
            String answer) {
    }

    public record CitationRequest(
            String answer,
            List<String> sourceIds) {
    }

    @PostMapping("/evaluate")
    public Map<String, Object> evaluate(
            @RequestBody EvaluationRequest request) {

        return evaluationService.evaluate(
                request.question(),
                request.answer());
    }

    @PostMapping("/verify-citations")
    public Map<String, Object> verifyCitations(
            @RequestBody CitationRequest request) {

        return evaluationService.verifyCitations(
                request.answer(),
                request.sourceIds());
    }
}
