
package com.example.smart_assistant.controller;

import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/rag")
public class EmbeddingController {

    private final EmbeddingModel embeddingModel;

    public EmbeddingController(EmbeddingModel embeddingModel) {
        this.embeddingModel = embeddingModel;
    }

    @GetMapping("/embedding")
    public Map<String, Object> generateEmbedding(
            @RequestParam String text) {

        float[] embedding = embeddingModel.embed(text);

        return Map.of(
                "inputText", text,
                "dimensions", embedding.length,
                "embedding", embedding
        );
    }
}
