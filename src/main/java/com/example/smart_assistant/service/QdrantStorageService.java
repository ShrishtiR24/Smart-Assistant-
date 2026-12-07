
package com.example.smart_assistant.service;

import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.ai.vectorstore.filter.Filter;

@Service
public class QdrantStorageService {

    private final VectorStore vectorStore;


    public QdrantStorageService(VectorStore vectorStore) {
        this.vectorStore = vectorStore;
    }

    public String storeChunks(List<String> chunks, String filename) {

        String documentId = UUID.randomUUID().toString();

        List<Document> documents = new ArrayList<>();

        for (int i = 0; i < chunks.size(); i++) {

            Map<String, Object> metadata = Map.of(
                    "documentId", documentId,
                    "filename", filename,
                    "chunkIndex", i
            );

            Document document = new Document(chunks.get(i), metadata);

            documents.add(document);
        }

        vectorStore.add(documents);

        return documentId;
    }
    public void deleteDocument(String documentId) {

        Filter.Expression filter = new FilterExpressionBuilder()
                .eq("documentId", documentId)
                .build();

        vectorStore.delete(filter);
    }

    public String storePageChunks(
            List<com.example.smart_assistant.dto.PageChunk> chunks,
            String filename) {

        String documentId = UUID.randomUUID().toString();

        List<Document> documents = new ArrayList<>();

        for (com.example.smart_assistant.dto.PageChunk chunk : chunks) {

            Map<String, Object> metadata = Map.of(
                    "documentId", documentId,
                    "filename", filename,
                    "chunkIndex", chunk.getChunkIndex(),
                    "pageNumber", chunk.getPageNumber()
            );

            documents.add(new Document(chunk.getText(), metadata));
        }

        vectorStore.add(documents);

        return documentId;
    }
}
