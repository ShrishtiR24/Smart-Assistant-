
package com.example.smart_assistant.repository;

import com.example.smart_assistant.entity.UploadedDocument;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UploadedDocumentRepository
        extends JpaRepository<UploadedDocument, String> {
}
