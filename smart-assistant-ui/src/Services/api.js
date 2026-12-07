const API_BASE_URL = (import.meta.env.VITE_API_BASE_URL || "").replace(/\/$/, "");

function apiUrl(path) {
  return `${API_BASE_URL}${path}`;
}

async function readResponse(response) {
  const raw = await response.text();
  let payload = null;

  if (raw) {
    try {
      payload = JSON.parse(raw);
    } catch {
      payload = raw;
    }
  }

  if (!response.ok) {
    const message =
      (payload && typeof payload === "object" &&
        (payload.message || payload.error || payload.detail)) ||
      (typeof payload === "string" && payload) ||
      `Request failed with status ${response.status}`;
    throw new Error(message);
  }

  if (payload && typeof payload === "object" && payload.success === false) {
    throw new Error(payload.message || "The request was not successful.");
  }

  return payload;
}

function unwrapData(payload) {
  return payload && typeof payload === "object" && "data" in payload
    ? payload.data
    : payload;
}

async function request(path, options = {}) {
  const response = await fetch(apiUrl(path), {
    ...options,
    headers: {
      ...(options.body instanceof FormData ? {} : { "Content-Type": "application/json" }),
      ...options.headers,
    },
  });
  return readResponse(response);
}

// PDF documents
export async function uploadPdf(file) {
  const formData = new FormData();
  formData.append("file", file);

  return request("/api/rag/store", {
    method: "POST",
    body: formData,
  });
}

export async function getDocuments() {
  const result = await request("/api/rag/documents");
  return Array.isArray(result) ? result : [];
}

export async function deleteDocument(documentId) {
  return request(`/api/rag/delete?documentId=${encodeURIComponent(documentId)}`, {
    method: "DELETE",
  });
}

export async function askQuestionByFile(question, documentId, signal) {
  return request(
    `/api/rag/ask-by-file?question=${encodeURIComponent(question)}&documentId=${encodeURIComponent(documentId)}`,
    { signal }
  );
}

export async function searchPdfChunks(query) {
  return request(`/api/rag/search?query=${encodeURIComponent(query)}`);
}

// Conversations
export async function createConversation(conversationId) {
  return request(
    `/api/persistent-chat/conversations/${encodeURIComponent(conversationId)}`,
    { method: "POST" }
  );
}

export async function getConversations() {
  const result = await request("/api/persistent-chat/conversations");
  const data = unwrapData(result);
  return Array.isArray(data) ? data : [];
}

export async function deleteConversation(conversationId) {
  return request(
    `/api/persistent-chat/conversations/${encodeURIComponent(conversationId)}`,
    { method: "DELETE" }
  );
}

// Messages and chat history
export async function getConversationMessages(conversationId) {
  const result = await request(
    `/api/persistent-chat/conversations/${encodeURIComponent(conversationId)}/messages`
  );
  const data = unwrapData(result);
  return Array.isArray(data) ? data : [];
}

export async function saveMessage(conversationId, role, content) {
  return request(
    `/api/persistent-chat/conversations/${encodeURIComponent(conversationId)}/messages`,
    {
      method: "POST",
      body: JSON.stringify({ role, content }),
    }
  );
}

export async function clearConversationMessages(conversationId) {
  return request(
    `/api/persistent-chat/conversations/${encodeURIComponent(conversationId)}/messages`,
    { method: "DELETE" }
  );
}

export async function updateMessage(messageId, content) {
  return request(`/api/persistent-chat/messages/${encodeURIComponent(messageId)}`, {
    method: "PUT",
    body: JSON.stringify({ content }),
  });
}

export async function deleteMessage(messageId) {
  return request(`/api/persistent-chat/messages/${encodeURIComponent(messageId)}`, {
    method: "DELETE",
  });
}

export async function searchConversationMessages(conversationId, keyword) {
  const query = new URLSearchParams({ keyword, page: "0", size: "100" });
  const result = await request(
    `/api/persistent-chat/conversations/${encodeURIComponent(conversationId)}/messages/search?${query}`
  );
  const data = unwrapData(result);
  return Array.isArray(data?.content) ? data.content : Array.isArray(data) ? data : [];
}

// Local Spring AI agent with read-only PDF search tools.
export async function askAgent(conversationId, question, documentId = "all", signal) {
  return request("/api/agent/chat", {
    method: "POST",
    body: JSON.stringify({
      conversationId,
      question,
      documentId: documentId === "all" ? null : documentId,
    }),
    signal,
  });
}

// Global RAG: standard response contains source metadata.
export async function askQuestion(conversationId, question, signal) {
  return request(
    `/api/advanced-rag/ask?conversationId=${encodeURIComponent(conversationId)}&question=${encodeURIComponent(question)}`,
    { signal }
  );
}

// Global RAG: stream the answer from the existing SSE endpoint.
export async function streamQuestion(conversationId, question, onChunk, signal) {
  const response = await fetch(
    apiUrl(
      `/api/advanced-rag/stream?conversationId=${encodeURIComponent(conversationId)}&question=${encodeURIComponent(question)}`
    ),
    {
      headers: { Accept: "text/event-stream" },
      signal,
    }
  );

  if (!response.ok) {
    await readResponse(response);
    throw new Error("Failed to stream the AI response.");
  }

  if (!response.body) {
    throw new Error("This browser did not provide a readable response stream.");
  }

  const reader = response.body.getReader();
  const decoder = new TextDecoder();
  let buffer = "";

  const emitEvent = (eventText) => {
    const dataLines = eventText
      .split(/\r?\n/)
      .filter((line) => line.startsWith("data:"))
      .map((line) => line.slice(5).replace(/^ /, ""));

    if (dataLines.length > 0) {
      const data = dataLines.join("\n");
      if (data) onChunk(data);
      return;
    }

    // Fallback for servers that return plain text instead of SSE framing.
    const plainText = eventText.trim();
    if (plainText && !plainText.startsWith("event:") && !plainText.startsWith(":")) {
      onChunk(plainText);
    }
  };

  try {
    while (true) {
      const { done, value } = await reader.read();
      if (done) break;

      buffer += decoder.decode(value, { stream: true });
      const events = buffer.split(/\r?\n\r?\n/);
      buffer = events.pop() || "";
      events.forEach(emitEvent);
    }

    buffer += decoder.decode();
    if (buffer.trim()) emitEvent(buffer);
  } finally {
    reader.releaseLock();
  }
}

// RAG answer evaluation and citation checks
export async function evaluateAnswer(question, answer) {
  return request("/api/rag/evaluation/evaluate", {
    method: "POST",
    body: JSON.stringify({ question, answer }),
  });
}

export async function verifyAnswerCitations(answer, sourceIds) {
  return request("/api/rag/evaluation/verify-citations", {
    method: "POST",
    body: JSON.stringify({ answer, sourceIds }),
  });
}
