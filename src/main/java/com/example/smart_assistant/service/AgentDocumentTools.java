package com.example.smart_assistant.service;

import com.example.smart_assistant.entity.UploadedDocument;
import org.springframework.ai.document.Document;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Read-only tools exposed to the local AI agent for uploaded PDF discovery
 * and semantic search. A new instance is created per agent request so the
 * selected-document scope and source list are isolated between users/requests.
 */
public class AgentDocumentTools {

    private final QdrantSearchService searchService;
    private final DocumentMetadataService documentMetadataService;
    private final String selectedDocumentId;
    private final List<Map<String, Object>> usedSources = new ArrayList<>();
    private final List<String> usedTools = new ArrayList<>();

    public AgentDocumentTools(
            QdrantSearchService searchService,
            DocumentMetadataService documentMetadataService,
            String selectedDocumentId) {
        this.searchService = searchService;
        this.documentMetadataService = documentMetadataService;
        this.selectedDocumentId = selectedDocumentId;
    }

    @Tool(
            name = "list_uploaded_pdfs",
            description = "List the PDF documents currently uploaded to this Smart Assistant workspace. Use this when the user asks which PDFs or documents are available, or asks for document names. This tool only reads document metadata."
    )
    public String listUploadedPdfs() {
        usedTools.add("list_uploaded_pdfs");

        List<UploadedDocument> documents = documentMetadataService.getAllDocuments();
        if (documents.isEmpty()) {
            return "There are currently no uploaded PDF documents.";
        }

        StringBuilder result = new StringBuilder("Uploaded PDF documents:\n");
        for (UploadedDocument document : documents) {
            result.append("- Filename: ")
                    .append(document.getFilename())
                    .append(" | Document ID: ")
                    .append(document.getDocumentId())
                    .append(" | Uploaded: ")
                    .append(document.getUploadedAt())
                    .append('\n');
        }
        return result.toString();
    }

    @Tool(
            name = "search_uploaded_pdf_content",
            description = "Search the text of uploaded PDF documents for passages relevant to a user's question. Use this for questions asking about facts, explanations, summaries, comparisons, or details contained in uploaded PDFs. The search is automatically restricted to the PDF selected in the UI when one is selected; otherwise it searches all uploaded PDFs. The result includes citation labels such as [S1], filename, page, and chunk index."
    )
    public String searchUploadedPdfContent(
            @ToolParam(description = "A concise semantic search query describing the information needed from the PDF document(s).") String query) {

        if (query == null || query.isBlank()) {
            return "Search query is empty. Provide a specific topic or question to search for.";
        }

        usedTools.add("search_uploaded_pdf_content");

        List<Document> matches = selectedDocumentId == null
                ? searchService.search(query.trim())
                : searchService.searchByDocumentId(query.trim(), selectedDocumentId);

        if (matches == null || matches.isEmpty()) {
            return selectedDocumentId == null
                    ? "No relevant passages were found in the uploaded PDFs for this query. Explain that the available PDFs did not return relevant information; do not invent an answer from document content."
                    : "No relevant passages were found in the selected PDF for this query. Explain that the selected PDF did not return relevant information; do not use other PDFs.";
        }

        StringBuilder result = new StringBuilder("Relevant PDF passages. Use the citation labels exactly as shown:\n\n");
        int index = usedSources.size() + 1;

        for (Document document : matches) {
            Map<String, Object> metadata = document.getMetadata();
            String documentId = stringValue(metadata.get("documentId"), "unknown");
            String filename = stringValue(metadata.get("filename"), "Unknown PDF");
            String chunkIndex = stringValue(metadata.get("chunkIndex"), "unknown");
            String pageNumber = stringValue(metadata.get("pageNumber"), "unknown");
            String sourceId = "S" + index++;

            Map<String, Object> source = new LinkedHashMap<>();
            source.put("sourceId", sourceId);
            source.put("documentId", documentId);
            source.put("filename", filename);
            source.put("chunkIndex", chunkIndex);
            source.put("pageNumber", pageNumber);
            usedSources.add(source);

            result.append('[').append(sourceId).append("] Filename: ")
                    .append(filename)
                    .append(" | Page: ").append(pageNumber)
                    .append(" | Chunk: ").append(chunkIndex)
                    .append("\n")
                    .append(limitText(document.getText(), 1800))
                    .append("\n\n");
        }

        return result.toString();
    }

    public List<Map<String, Object>> getUsedSources() {
        return List.copyOf(usedSources);
    }

    public List<String> getUsedTools() {
        return List.copyOf(usedTools);
    }

    public String getSelectedDocumentId() {
        return selectedDocumentId;
    }

    private static String stringValue(Object value, String fallback) {
        return value == null ? fallback : String.valueOf(value);
    }

    private static String limitText(String text, int maxLength) {
        if (text == null || text.isBlank()) {
            return "[No text content returned for this passage]";
        }
        String clean = text.trim();
        if (clean.length() <= maxLength) {
            return clean;
        }
        return clean.substring(0, maxLength) + " … [passage truncated]";
    }
}
