
package com.example.smart_assistant.service;

import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class ChunkEmbeddingService {

    private final EmbeddingModel embeddingModel;

    public ChunkEmbeddingService(EmbeddingModel embeddingModel) {
        this.embeddingModel = embeddingModel;
    }

    public List<float[]> generateEmbeddings(List<String> chunks) {

        List<float[]> embeddings = new ArrayList<>();

        for (String chunk : chunks) {

            float[] vector = embeddingModel.embed(chunk);

            embeddings.add(vector);
        }

        return embeddings;
    }
}
