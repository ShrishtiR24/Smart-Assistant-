# Smart Assistant AI Agent

A local AI-powered document assistant built with **Java, Spring Boot, Spring AI, React, Ollama, MySQL, and Qdrant**. It lets users upload PDF files, ask questions about their documents using Retrieval-Augmented Generation (RAG), and use an AI agent that can call read-only tools to find uploaded PDFs and search their content.

## Features

- **PDF upload and processing** — extract PDF text page by page and split it into searchable chunks.
- **Vector search** — generate embeddings with Ollama and store/search document chunks in Qdrant.
- **Document RAG** — ask questions across uploaded PDFs or restrict questions to a selected PDF.
- **AI agent with tool calling** — use Spring AI tools to list uploaded PDFs and search relevant PDF passages.
- **Source references** — return document names, page numbers, chunk indexes, and source labels for retrieved passages.
- **Streaming responses** — stream standard RAG answers from the backend.
- **Conversation history** — create, reopen, search, update, and delete conversations and messages using MySQL.
- **RAG evaluation** — evaluate an answer and verify citations through backend endpoints.
- **Local model execution** — use Ollama models locally instead of a paid hosted LLM API.

## Technology Stack

| Layer | Technologies |
|---|---|
| Backend | Java 21, Spring Boot 4.2.0, Spring AI 2.1.0 |
| Frontend | React 19, Vite 8, JavaScript, Lucide React |
| Chat model | Ollama `llama3.2:3b` |
| Embedding model | Ollama `nomic-embed-text` |
| Vector database | Qdrant |
| Relational database | MySQL, Spring Data JPA |
| PDF processing | Apache PDFBox |

## Architecture

```text
React + Vite frontend
        |
        | REST API / Server-Sent Events
        v
Spring Boot + Spring AI backend
        |
        +---- Ollama
        |       +---- llama3.2:3b (chat and agent)
        |       +---- nomic-embed-text (embeddings)
        |
        +---- Qdrant (document vectors and semantic search)
        |
        +---- MySQL (conversations, messages, document metadata)
```

## Prerequisites

Install and configure the following before running the application:

- Java Development Kit (JDK) 21
- MySQL Server
- Ollama
- Qdrant
- Node.js 20.19+ or 22.12+, with npm

Pull the required Ollama models:

```powershell
ollama pull llama3.2:3b
ollama pull nomic-embed-text
```

Create the MySQL database:

```sql
CREATE DATABASE smart_assistant;
```

Start Qdrant using the executable for your operating system. The default local configuration used by this project expects the Qdrant HTTP API on port `6333` and gRPC on port `6334`.

Ollama is expected at `http://localhost:11434`.

## Run Locally on Windows

Run each service in its own PowerShell window and keep the windows open while using the application.

### 1. Start Qdrant

Open the folder containing `qdrant.exe` and run:

```powershell
.\qdrant.exe
```

Verify the service from another PowerShell window:

```powershell
Invoke-RestMethod http://localhost:6333/
```

### 2. Start Ollama

Ollama usually runs as a Windows background service. Verify it is responding:

```powershell
Invoke-RestMethod http://localhost:11434/api/tags
```

Make sure both `llama3.2:3b` and `nomic-embed-text` are available.

### 3. Start the Spring Boot backend

Open PowerShell in the repository root (the folder containing `pom.xml`). Set the database credentials for the current PowerShell session:

```powershell
$env:DB_USERNAME = "root"
$env:DB_PASSWORD = "YOUR_MYSQL_PASSWORD"
```

Replace the password locally. Do not commit database credentials to Git.

Start the backend:

```powershell
.\mvnw.cmd spring-boot:run
```

The backend runs on `http://localhost:8080` with the current default configuration.

### 4. Start the React frontend

Open another PowerShell window:

```powershell
cd .\smart-assistant-ui
npm install
npm run dev
```

Open the frontend at:

```text
http://localhost:5173
```

During local development, Vite proxies `/api` requests to the Spring Boot backend at `http://localhost:8080`.

## Using the AI Agent

1. Open the application and create a new conversation.
2. Upload one or more PDF files from the sidebar.
3. In the chat toolbar, choose **AI Agent (tool calling)** from the Assistant selector.
4. Ask the agent to list uploaded PDFs or ask a question that requires information from a PDF.
5. To search only one document, select that PDF in the **Ask about** selector before sending the question.

The agent exposes these read-only tools:

| Tool | Purpose |
|---|---|
| `list_uploaded_pdfs` | Lists the PDFs uploaded to the workspace. |
| `search_uploaded_pdf_content` | Performs semantic search over all uploaded PDFs or the selected PDF. |

The agent can answer general questions directly. For questions about uploaded PDF content, it is instructed to search the document collection and cite retrieved passages using source labels such as `[S1]`. Tool selection is performed by the configured Ollama model, so tool use can depend on the prompt and model response.

## Main API Routes

| Method | Route | Purpose |
|---|---|---|
| `POST` | `/api/rag/store` | Upload and store a PDF. Send the file as multipart form data using the `file` field. |
| `GET` | `/api/rag/documents` | List uploaded PDF metadata. |
| `GET` | `/api/rag/search?query=...` | Search relevant PDF chunks. |
| `GET` | `/api/rag/ask?question=...` | Ask a question across uploaded PDFs. |
| `GET` | `/api/rag/ask-by-file?question=...&documentId=...` | Ask a question within one selected PDF. |
| `DELETE` | `/api/rag/delete?documentId=...` | Delete a document from Qdrant and MySQL. |
| `POST` | `/api/agent/chat` | Send a question to the AI agent. |
| `GET` | `/api/advanced-rag/ask?conversationId=...&question=...` | Get a standard advanced RAG response. |
| `GET` | `/api/advanced-rag/stream?conversationId=...&question=...` | Stream an advanced RAG response. |
| `POST` | `/api/rag/evaluation/evaluate` | Evaluate a question and answer. |
| `POST` | `/api/rag/evaluation/verify-citations` | Verify citation labels in an answer. |

## AI Agent Request Example

`POST /api/agent/chat`

```json
{
  "conversationId": "YOUR_EXISTING_CONVERSATION_ID",
  "question": "Summarize the main approach described in my uploaded PDF.",
  "documentId": null
}
```

Set `documentId` to a specific uploaded document ID to restrict the agent's PDF search to that document. Use `null` to search across the uploaded PDF library.

The response includes the generated answer, tools used, document scope, and source metadata.

## Configuration

The backend configuration is in `src/main/resources/application.properties`. The main local settings are:

- Ollama base URL: `http://localhost:11434`
- Chat model: `llama3.2:3b`
- Embedding model: `nomic-embed-text`
- MySQL database: `smart_assistant`
- Qdrant host: `localhost`
- Qdrant gRPC port: `6334`
- Qdrant collection: `smart-assistant-vectors`

Database credentials are supplied through environment variables:

- `DB_USERNAME`
- `DB_PASSWORD`

The frontend API helper uses the Vite `/api` proxy during local development. An optional `VITE_API_BASE_URL` can be set in a local `.env` file when connecting to a separately hosted backend. Do not commit real credentials or private environment files.

## Security Notes

- Keep database passwords and other secrets out of source code and Git history.
- Do not expose MySQL, Qdrant, or Ollama ports directly to the public internet.
- The current AI agent tools are read-only: they list uploaded PDF metadata and search PDF content; they do not modify or delete documents.
- Only upload documents that you are permitted to process.

## Current Scope

This repository is a local-development/demo application. It expects MySQL, Qdrant, and Ollama to be available to the backend. A public deployment requires additional configuration for hosting these services, network access, CORS, secrets, and persistent storage.
