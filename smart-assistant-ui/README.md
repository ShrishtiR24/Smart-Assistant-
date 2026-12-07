# Smart Assistant — React frontend

This frontend connects to the existing Spring Boot API at `http://localhost:8080` through the Vite `/api` development proxy.

## Requirements

- Node.js and npm
- Spring Boot backend running at `http://localhost:8080`
- Ollama, Qdrant and MySQL running for the backend features that depend on them

## Run locally

```powershell
cd C:\Users\qwert\Downloads\smart-assistant\smart-assistant-ui
npm install
npm run dev
```

Open `http://localhost:5173`.

## Included frontend features

- Create, list, reopen and delete persistent conversations
- Load saved message history after a refresh
- Stream RAG answers or use standard RAG mode with source metadata
- Ask across all uploaded PDFs or select a single PDF for file-specific questions
- Upload multiple PDFs and delete uploaded documents
- Search messages in the current conversation
- Edit and delete saved messages; clear a conversation's messages
- Stop an in-progress streaming response
- Evaluate the latest answer and verify citations when source metadata is available

## API base URL

For local development, Vite proxies `/api/*` to `http://localhost:8080`. For a different backend address, create a `.env` file with:

```text
VITE_API_BASE_URL=http://your-backend-host:8080
```

When using a separate production frontend host, configure the backend CORS policy for that host.

## Notes

- The backend stream endpoint persists completed streamed question/answer pairs itself. The frontend reloads history after a completed stream.
- File-specific RAG uses the backend `/api/rag/ask-by-file` endpoint and saves the resulting messages through the persistent-chat API.
- Citation verification uses the source IDs returned by standard (non-streaming) RAG mode. The current streaming endpoint returns text chunks only, not source metadata.
- An AI Agent/tool-calling screen is not included because this backend snapshot does not expose an agent endpoint.
