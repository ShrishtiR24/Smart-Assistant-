
package com.example.smart_assistant.service;

import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class QdrantSearchService {

    private final VectorStore vectorStore;

    public QdrantSearchService(VectorStore vectorStore) {
        this.vectorStore = vectorStore;
    }

    public List<Document> search(String query) {

        SearchRequest request = SearchRequest.builder()
                .query(query)
                .topK(5)
                .build();

        return vectorStore.similaritySearch(request);
    }


    public List<Document> searchByFilename(String query, String filename) {

        SearchRequest request = SearchRequest.builder()
                .query(query)
                .topK(5)
                .filterExpression("filename == '" +
                        filename.replace("'", "\\'") + "'")
                .build();

        return vectorStore.similaritySearch(request);
    }
    public List<Document> searchByDocumentId(
            String query, String documentId) {

        SearchRequest request = SearchRequest.builder()
                .query(query)
                .topK(5)
                .filterExpression(
                        "documentId == '" + documentId + "'"
                )
                .build();

        return vectorStore.similaritySearch(request);
    }
}
