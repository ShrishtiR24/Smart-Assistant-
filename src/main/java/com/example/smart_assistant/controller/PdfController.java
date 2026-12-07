
package com.example.smart_assistant.controller;


import com.example.smart_assistant.entity.UploadedDocument;
import com.example.smart_assistant.service.*;

import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.web.bind.annotation.CrossOrigin;

@CrossOrigin(origins = "http://localhost:5173")
@RestController
@RequestMapping("/api/rag")
public class PdfController {

    private final PdfExtractionService pdfExtractionService;
    private final TextChunkingService textChunkingService;
    private final ChunkEmbeddingService chunkEmbeddingService;
    private final VectorStore vectorStore;
    private final QdrantStorageService qdrantStorageService;
    private final QdrantSearchService qdrantSearchService;
    private final RagService ragService;
    private final DocumentMetadataService documentMetadataService;
    private final PageChunkingService pageChunkingService;


    public PdfController(
            PdfExtractionService pdfExtractionService,
            TextChunkingService textChunkingService,
            ChunkEmbeddingService chunkEmbeddingService,
            VectorStore vectorStore,
            QdrantStorageService qdrantStorageService,
            QdrantSearchService qdrantSearchService,
            RagService ragService,
            DocumentMetadataService documentMetadataService, PageChunkingService pageChunkingService) {

        this.pdfExtractionService = pdfExtractionService;
        this.textChunkingService = textChunkingService;
        this.chunkEmbeddingService = chunkEmbeddingService;
        this.vectorStore = vectorStore;
        this.qdrantStorageService = qdrantStorageService;
        this.qdrantSearchService = qdrantSearchService;
        this.ragService = ragService;
        this.documentMetadataService = documentMetadataService;
        this.pageChunkingService = pageChunkingService;
    }

    // Extract PDF text
    @PostMapping(value = "/extract",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, Object> extractPdf(
            @RequestParam("file") MultipartFile file) throws IOException {

        validatePdf(file);

        String extractedText = pdfExtractionService.extractText(file);

        return Map.of(
                "filename", file.getOriginalFilename(),
                "extractedText", extractedText
        );
    }

    // Extract and split into chunks
    @PostMapping(value = "/chunks",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, Object> extractAndChunk(
            @RequestParam("file") MultipartFile file) throws IOException {

        validatePdf(file);

        String text = pdfExtractionService.extractText(file);
        List<String> chunks = textChunkingService.splitIntoChunks(text);

        return Map.of(
                "totalChunks", chunks.size(),
                "chunks", chunks
        );
    }

    // Generate embeddings
    @PostMapping(value = "/embed",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, Object> generateChunkEmbeddings(
            @RequestParam("file") MultipartFile file) throws IOException {

        validatePdf(file);

        String text = pdfExtractionService.extractText(file);
        List<String> chunks = textChunkingService.splitIntoChunks(text);

        List<float[]> embeddings =
                chunkEmbeddingService.generateEmbeddings(chunks);

        return Map.of(
                "totalChunks", chunks.size(),
                "totalEmbeddings", embeddings.size(),
                "dimensions", embeddings.isEmpty()
                        ? 0 : embeddings.get(0).length
        );
    }

    // Upload directly to VectorStore (without MySQL metadata)
    @PostMapping(value = "/upload",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, Object> uploadToVectorStore(
            @RequestParam("file") MultipartFile file) throws IOException {

        validatePdf(file);

        String filename = file.getOriginalFilename();
        String text = pdfExtractionService.extractText(file);

        List<String> chunks = textChunkingService.splitIntoChunks(text);

        String documentId = UUID.randomUUID().toString();

        List<Document> documents = new ArrayList<>();

        for (int i = 0; i < chunks.size(); i++) {

            Map<String, Object> metadata = Map.of(
                    "documentId", documentId,
                    "filename", filename,
                    "chunkIndex", i
            );

            documents.add(new Document(chunks.get(i), metadata));
        }

        vectorStore.add(documents);

        return Map.of(
                "message", "PDF chunks stored successfully in Qdrant",
                "documentId", documentId,
                "filename", filename,
                "totalChunks", chunks.size(),
                "storedChunks", documents.size()
        );
    }


    @PostMapping(value = "/store",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, Object> uploadAndStorePdf(
            @RequestParam("file") MultipartFile file) throws IOException {

        validatePdf(file);

        // Extract PDF page-wise
        List<String> pages = pdfExtractionService.extractPages(file);

        // Create chunks while preserving page numbers
        List<com.example.smart_assistant.dto.PageChunk> chunks =
                pageChunkingService.createChunks(pages);

        // Store chunks with page metadata in Qdrant
        String documentId = qdrantStorageService.storePageChunks(
                chunks,
                file.getOriginalFilename()
        );

        // Store document metadata in MySQL
        documentMetadataService.saveDocument(
                documentId,
                file.getOriginalFilename()
        );

        return Map.of(
                "filename", file.getOriginalFilename(),
                "documentId", documentId,
                "totalPages", pages.size(),
                "totalChunks", chunks.size(),
                "storedChunks", chunks.size(),
                "message", "PDF stored successfully with page metadata"
        );
    }


    // Validate PDF
    private void validatePdf(MultipartFile file) {

        if (file.isEmpty()) {
            throw new IllegalArgumentException("Please upload a PDF file");
        }

        if (file.getOriginalFilename() == null ||
                !file.getOriginalFilename().toLowerCase().endsWith(".pdf")) {
            throw new IllegalArgumentException("Only PDF files are allowed");
        }
    }

    // Search across all uploaded PDFs

    @GetMapping("/search")
    public Map<String, Object> searchPdf(
            @RequestParam("query") String query) {

        List<Document> results = qdrantSearchService.search(query);

        List<Map<String, Object>> formattedResults = results.stream()
                .map(document -> Map.<String, Object>of(
                        "text", document.getText(),
                        "documentId", document.getMetadata()
                                .getOrDefault("documentId", "Unknown"),
                        "filename", document.getMetadata()
                                .getOrDefault("filename", "Unknown"),
                        "pageNumber", document.getMetadata()
                                .getOrDefault("pageNumber", "Unknown"),
                        "chunkIndex", document.getMetadata()
                                .getOrDefault("chunkIndex", "Unknown")
                ))
                .toList();

        return Map.of(
                "query", query,
                "totalResults", formattedResults.size(),
                "results", formattedResults
        );
    }

    // Ask question across all PDFs WITH SOURCE CITATIONS
    @GetMapping("/ask")
    public Map<String, Object> ask(
            @RequestParam("question") String question) {

        return ragService.askQuestionWithSources(question);
    }

    // Delete from Qdrant and MySQL
    @DeleteMapping("/delete")
    public Map<String, Object> deleteDocument(
            @RequestParam("documentId") String documentId) {

        qdrantStorageService.deleteDocument(documentId);
        documentMetadataService.deleteDocument(documentId);

        return Map.of(
                "documentId", documentId,
                "message", "Document deleted successfully from Qdrant and MySQL"
        );
    }

    // List uploaded documents
    @GetMapping("/documents")
    public List<UploadedDocument> getAllDocuments() {
        return documentMetadataService.getAllDocuments();
    }

    // Search within a specific PDF
    @GetMapping("/search-by-file")
    public List<Document> searchByFile(
            @RequestParam String query,
            @RequestParam String documentId) {

        return ragService.searchByDocumentId(query, documentId);
    }

    // Ask questions within a specific PDF
    @GetMapping("/ask-by-file")
    public Map<String, Object> askByFile(
            @RequestParam String question,
            @RequestParam String documentId) {

        String answer = ragService.askQuestionFromDocument(
                question, documentId
        );

        return Map.of(
                "documentId", documentId,
                "question", question,
                "answer", answer
        );
    }
}
