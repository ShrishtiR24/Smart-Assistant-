# AI Agent acceptance test

Run these checks after Qdrant, Ollama, MySQL, backend, and frontend are running.

1. Create a new conversation and switch **Assistant** to **AI Agent (tool calling)**.
2. Ask: `List the PDFs uploaded in this workspace.` Expected: the answer is based on `list_uploaded_pdfs`; the UI displays the tool name.
3. Ask: `Summarize the main approach described in my uploaded PDF.` Expected: `search_uploaded_pdf_content` is called; the answer includes citations such as `[S1]` and the UI lists returned source metadata.
4. Select one PDF in **Ask about**, then ask a question about it. Expected: search is restricted to that selected document.
5. Ask a general question such as `Explain what a REST API is.` Expected: the agent can answer without searching PDFs.
6. Refresh the browser and reopen the conversation. Expected: the user question and agent answer are present in the existing chat history.

If a document question returns no source metadata and `toolsUsed` is empty, the model did not call a tool on that turn; inspect backend logs rather than assuming retrieval ran.
