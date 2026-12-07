
package com.example.smart_assistant.service;

import com.example.smart_assistant.entity.UploadedDocument;
import com.example.smart_assistant.repository.UploadedDocumentRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class DocumentMetadataService {

    private final UploadedDocumentRepository repository;

    public DocumentMetadataService(
            UploadedDocumentRepository repository) {
        this.repository = repository;
    }

    public void saveDocument(String documentId, String filename) {

        UploadedDocument document = new UploadedDocument(
                documentId,
                filename,
                "PDF",
                LocalDateTime.now()
        );

        repository.save(document);
    }

    public List<UploadedDocument> getAllDocuments() {
        return repository.findAll();
    }

    public void deleteDocument(String documentId) {
        repository.deleteById(documentId);
    }
}
