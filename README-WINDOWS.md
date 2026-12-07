# Smart Assistant — Windows setup

This package keeps the existing local stack and adds a read-only Spring AI tool-calling agent.

## Requirements

- Java 21
- MySQL running with a database named `smart_assistant`
- Ollama running at `http://localhost:11434`
- `llama3.2:3b` and `nomic-embed-text` pulled in Ollama
- Qdrant running at `localhost:6333` (HTTP) and `localhost:6334` (gRPC)
- Node.js 20.19+ or 22.12+ for the frontend (Vite 8 requirement)

## Start the services

Open separate PowerShell windows and keep each process running.

### 1. Qdrant

```powershell
& "C:\Users\qwert\Downloads\qdrant-x86_64-pc-windows-msvc\qdrant.exe"
```

If Qdrant is in another folder, replace the path with its actual location.

### 2. Ollama

Ollama usually runs as a Windows background service. Verify it with:

```powershell
Invoke-RestMethod http://localhost:11434/api/tags
```

If the required models are missing, run:

```powershell
ollama pull llama3.2:3b
ollama pull nomic-embed-text
```

### 3. Backend

The MySQL password is not embedded in this package. In the backend PowerShell window, set it locally (do not paste it into source files or chat):

```powershell
cd C:\Users\qwert\Downloads\smart-assistant
$env:DB_USERNAME = "root"
$env:DB_PASSWORD = "YOUR_EXISTING_MYSQL_PASSWORD"
.\mvnw.cmd spring-boot:run
```

The database `smart_assistant` must already exist. The backend uses port 8080.

### 4. Frontend

In another PowerShell window:

```powershell
cd C:\Users\qwert\Downloads\smart-assistant\smart-assistant-ui
npm install
npm run dev
```

Open `http://localhost:5173`.

## AI Agent feature

In the chat toolbar, select **Assistant → AI Agent (tool calling)**.

Available read-only tools:

- `list_uploaded_pdfs`: lists the current PDF library.
- `search_uploaded_pdf_content`: semantic search in all PDFs, or only the PDF selected in the **Ask about** dropdown.

The agent route is:

```text
POST http://localhost:8080/api/agent/chat
Content-Type: application/json

{
  "conversationId": "an-existing-conversation-id",
  "question": "Summarize the uploaded PDF",
  "documentId": null
}
```

The endpoint returns `answer`, `toolsUsed`, and `sources`. The agent turn is persisted to the existing MySQL conversation.

You can also smoke-test the endpoint from PowerShell after creating a conversation in the UI (replace the sample ID):

```powershell
$conversationId = "PASTE_AN_EXISTING_CONVERSATION_ID"
$body = @{
  conversationId = $conversationId
  question = "List the PDFs uploaded in this workspace."
  documentId = $null
} | ConvertTo-Json

Invoke-RestMethod -Uri "http://localhost:8080/api/agent/chat" -Method Post -ContentType "application/json" -Body $body | ConvertTo-Json -Depth 10
```

For a document question, try: `Summarize the main approach described in my uploaded PDF.` The response should include a non-empty `toolsUsed` list and PDF `sources` when the model invokes semantic search.

## Important notes

- The new agent tools are read-only; they cannot delete or modify files.
- If the model does not invoke a tool when asked about uploaded PDF content, confirm that Ollama is reachable and `llama3.2:3b` is installed, then inspect backend logs. Model tool selection can vary with prompt wording.
- The old RAG mode remains available and is unchanged.
