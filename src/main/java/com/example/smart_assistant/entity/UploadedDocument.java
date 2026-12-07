
package com.example.smart_assistant.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

@Entity
@Table(name = "uploaded_documents")
public class UploadedDocument {

    @Id
    private String documentId;

    private String filename;

    private String fileType;

    private LocalDateTime uploadedAt;

    public UploadedDocument() {
    }

    public UploadedDocument(
            String documentId,
            String filename,
            String fileType,
            LocalDateTime uploadedAt) {

        this.documentId = documentId;
        this.filename = filename;
        this.fileType = fileType;
        this.uploadedAt = uploadedAt;
    }

    public String getDocumentId() {
        return documentId;
    }

    public void setDocumentId(String documentId) {
        this.documentId = documentId;
    }

    public String getFilename() {
        return filename;
    }

    public void setFilename(String filename) {
        this.filename = filename;
    }

    public String getFileType() {
        return fileType;
    }

    public void setFileType(String fileType) {
        this.fileType = fileType;
    }

    public LocalDateTime getUploadedAt() {
        return uploadedAt;
    }

    public void setUploadedAt(LocalDateTime uploadedAt) {
        this.uploadedAt = uploadedAt;
    }
}
