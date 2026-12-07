import { useEffect, useMemo, useRef, useState } from "react";
import {
  AlertCircle,
  Bot,
  Check,
  CheckCircle2,
  ChevronDown,
  ClipboardCopy,
  FileText,
  ListChecks,
  LoaderCircle,
  Menu,
  MessageSquare,
  Pencil,
  Plus,
  Search,
  Send,
  Sparkles,
  StopCircle,
  Trash2,
  Upload,
  User,
  X,
} from "lucide-react";
import {
  askAgent,
  askQuestion,
  askQuestionByFile,
  clearConversationMessages,
  createConversation,
  deleteConversation,
  deleteDocument,
  deleteMessage,
  evaluateAnswer,
  getConversationMessages,
  getConversations,
  getDocuments,
  saveMessage,
  searchConversationMessages,
  streamQuestion,
  updateMessage,
  uploadPdf,
  verifyAnswerCitations,
} from "./Services/api.js";
import "./App.css";

const TITLE_STORAGE_KEY = "smart-assistant-conversation-titles";

function readTitles() {
  try {
    return JSON.parse(localStorage.getItem(TITLE_STORAGE_KEY) || "{}");
  } catch {
    return {};
  }
}

function saveTitles(titles) {
  try {
    localStorage.setItem(TITLE_STORAGE_KEY, JSON.stringify(titles));
  } catch {
    // Chat functionality should continue even when browser storage is unavailable.
  }
}

function dateValue(value) {
  if (Array.isArray(value)) {
    const [year, month, day, hour = 0, minute = 0, second = 0] = value;
    return new Date(year, month - 1, day, hour, minute, second);
  }
  return value ? new Date(value) : null;
}

function conversationDate(value) {
  const date = dateValue(value);
  if (!date || Number.isNaN(date.getTime())) return "Conversation";
  return date.toLocaleDateString(undefined, {
    day: "numeric",
    month: "short",
    year: date.getFullYear() === new Date().getFullYear() ? undefined : "numeric",
  });
}

function messageTime(value) {
  const date = dateValue(value);
  if (!date || Number.isNaN(date.getTime())) return "";
  return date.toLocaleTimeString([], { hour: "2-digit", minute: "2-digit" });
}

function responseData(result) {
  return result && typeof result === "object" && "data" in result
    ? result.data
    : result;
}

function ToolbarDropdown({ label, value, options, onChange, icon: Icon, disabled = false }) {
  const [open, setOpen] = useState(false);
  const dropdownRef = useRef(null);
  const selectedOption = options.find((option) => option.value === value);

  useEffect(() => {
    if (!open) return undefined;

    const handlePointerDown = (event) => {
      if (!dropdownRef.current?.contains(event.target)) setOpen(false);
    };
    const handleKeyDown = (event) => {
      if (event.key === "Escape") setOpen(false);
    };

    document.addEventListener("pointerdown", handlePointerDown);
    document.addEventListener("keydown", handleKeyDown);
    return () => {
      document.removeEventListener("pointerdown", handlePointerDown);
      document.removeEventListener("keydown", handleKeyDown);
    };
  }, [open]);

  return (
    <div className={`toolbar-select ${open ? "is-open" : ""}`} ref={dropdownRef}>
      <span className="toolbar-select-label">{label}</span>
      <div className="toolbar-select-control">
        <button
          type="button"
          className="toolbar-select-trigger"
          aria-haspopup="listbox"
          aria-expanded={open}
          disabled={disabled}
          onClick={() => setOpen((previous) => !previous)}
        >
          {Icon && <Icon size={16} aria-hidden="true" />}
          <span>{selectedOption?.label || "Select an option"}</span>
          <ChevronDown size={15} className={open ? "chevron-open" : ""} aria-hidden="true" />
        </button>

        {open && !disabled && (
          <div className="toolbar-select-menu" role="listbox" aria-label={label}>
            {options.map((option) => (
              <button
                type="button"
                role="option"
                aria-selected={option.value === value}
                key={option.value}
                className={`toolbar-select-option ${option.value === value ? "selected" : ""}`}
                onClick={() => {
                  onChange(option.value);
                  setOpen(false);
                }}
              >
                <span>{option.label}</span>
                {option.value === value && <Check size={15} aria-hidden="true" />}
              </button>
            ))}
          </div>
        )}
      </div>
    </div>
  );
}

function App() {
  const [messages, setMessages] = useState([]);
  const [question, setQuestion] = useState("");
  const [documents, setDocuments] = useState([]);
  const [conversations, setConversations] = useState([]);
  const [conversationId, setConversationId] = useState(null);
  const [conversationTitles, setConversationTitles] = useState(readTitles);
  const [menuOpen, setMenuOpen] = useState(true);
  const [loading, setLoading] = useState(false);
  const [bootstrapping, setBootstrapping] = useState(true);
  const [uploading, setUploading] = useState(false);
  const [uploadMessage, setUploadMessage] = useState("");
  const [notice, setNotice] = useState("");
  const [selectedDocumentId, setSelectedDocumentId] = useState("all");
  const [responseMode, setResponseMode] = useState("stream");
  const [assistantMode, setAssistantMode] = useState("rag");
  const [activeSources, setActiveSources] = useState([]);
  const [activeTools, setActiveTools] = useState([]);
  const [evaluation, setEvaluation] = useState(null);
  const [citationCheck, setCitationCheck] = useState(null);
  const [searchText, setSearchText] = useState("");
  const [searchResults, setSearchResults] = useState(null);
  const [searching, setSearching] = useState(false);
  const [editingMessageId, setEditingMessageId] = useState(null);
  const [editDraft, setEditDraft] = useState("");

  const abortControllerRef = useRef(null);
  const conversationIdRef = useRef(null);
  const chatEndRef = useRef(null);
  const fileInputRef = useRef(null);

  useEffect(() => {
    conversationIdRef.current = conversationId;
  }, [conversationId]);

  useEffect(() => {
    saveTitles(conversationTitles);
  }, [conversationTitles]);

  useEffect(() => {
    let cancelled = false;

    const initialise = async () => {
      setBootstrapping(true);
      const [documentResult, conversationResult] = await Promise.allSettled([
        getDocuments(),
        getConversations(),
      ]);

      if (cancelled) return;

      if (documentResult.status === "fulfilled") {
        setDocuments(documentResult.value);
      } else {
        setNotice(`Could not load documents: ${documentResult.reason.message}`);
      }

      if (conversationResult.status === "fulfilled") {
        const sorted = [...conversationResult.value].sort((a, b) => {
          const first = dateValue(a.createdAt)?.getTime() || 0;
          const second = dateValue(b.createdAt)?.getTime() || 0;
          return second - first;
        });
        setConversations(sorted);

        if (sorted.length > 0) {
          const latestId = sorted[0].conversationId;
          conversationIdRef.current = latestId;
          setConversationId(latestId);
          try {
            const history = await getConversationMessages(latestId);
            if (!cancelled) {
              setMessages(history);
              const firstQuestion = history.find((item) => item.role === "USER")?.content;
              if (firstQuestion && !conversationTitles[latestId]) {
                setConversationTitles((previous) => ({
                  ...previous,
                  [latestId]: firstQuestion.slice(0, 42),
                }));
              }
            }
          } catch (error) {
            if (!cancelled) setNotice(`Could not load chat history: ${error.message}`);
          }
        }
      } else {
        setNotice(`Could not load conversations: ${conversationResult.reason.message}`);
      }

      if (!cancelled) setBootstrapping(false);
    };

    initialise();
    return () => {
      cancelled = true;
    };
    // Initial data is intentionally loaded once when the app starts.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  useEffect(() => {
    chatEndRef.current?.scrollIntoView({ behavior: "smooth", block: "end" });
  }, [messages, loading]);

  const currentConversationTitle = useMemo(() => {
    if (!conversationId) return "New conversation";
    return conversationTitles[conversationId] || "New conversation";
  }, [conversationId, conversationTitles]);

  const refreshConversations = async () => {
    const all = await getConversations();
    const sorted = [...all].sort((a, b) => {
      const first = dateValue(a.createdAt)?.getTime() || 0;
      const second = dateValue(b.createdAt)?.getTime() || 0;
      return second - first;
    });
    setConversations(sorted);
  };

  const loadHistory = async (id) => {
    const history = await getConversationMessages(id);
    if (conversationIdRef.current === id) setMessages(history);
    return history;
  };

  const abortCurrentRequest = () => {
    if (abortControllerRef.current) {
      abortControllerRef.current.abort();
      abortControllerRef.current = null;
    }
  };

  const selectConversation = async (id) => {
    if (id === conversationIdRef.current) return;
    abortCurrentRequest();
    conversationIdRef.current = id;
    setConversationId(id);
    setMessages([]);
    setActiveSources([]);
    setActiveTools([]);
    setEvaluation(null);
    setCitationCheck(null);
    setSearchResults(null);
    setNotice("");
    setLoading(false);

    try {
      const history = await getConversationMessages(id);
      if (conversationIdRef.current === id) setMessages(history);
    } catch (error) {
      setNotice(`Could not open conversation: ${error.message}`);
    }
  };

  const newChat = async () => {
    abortCurrentRequest();
    setLoading(false);
    setNotice("");

    try {
      const generatedId = crypto.randomUUID();
      const result = await createConversation(generatedId);
      const data = responseData(result);
      const newId = data?.conversationId || generatedId;

      conversationIdRef.current = newId;
      setConversationId(newId);
      setMessages([]);
      setQuestion("");
      setSelectedDocumentId("all");
      setActiveSources([]);
      setActiveTools([]);
      setEvaluation(null);
      setCitationCheck(null);
      setSearchResults(null);
      setConversationTitles((previous) => ({ ...previous, [newId]: "New conversation" }));
      await refreshConversations();
    } catch (error) {
      setNotice(`Could not create a new conversation: ${error.message}`);
    }
  };

  const setAssistantText = (clientId, content) => {
    setMessages((previous) =>
      previous.map((item) =>
        item.clientId === clientId ? { ...item, content } : item
      )
    );
  };

  const sendMessage = async (questionOverride) => {
    const userQuestion = (questionOverride ?? question).trim();
    const activeId = conversationIdRef.current;
    if (!userQuestion || loading) return;

    if (!activeId) {
      setNotice("Click New Chat before sending your first message.");
      return;
    }

    const userClientId = crypto.randomUUID();
    const assistantClientId = crypto.randomUUID();
    setMessages((previous) => [
      ...previous,
      { clientId: userClientId, role: "USER", content: userQuestion },
      { clientId: assistantClientId, role: "ASSISTANT", content: "" },
    ]);
    setQuestion("");
    setLoading(true);
    setNotice("");
    setActiveSources([]);
    setActiveTools([]);
    setEvaluation(null);
    setCitationCheck(null);
    setSearchResults(null);

    if (!messages.some((item) => item.role === "USER")) {
      setConversationTitles((previous) => ({
        ...previous,
        [activeId]: userQuestion.slice(0, 42),
      }));
    }

    let streamedAnswer = "";
    const controller = new AbortController();
    abortControllerRef.current = controller;

    try {
      if (assistantMode === "agent") {
        const result = await askAgent(
          activeId,
          userQuestion,
          selectedDocumentId,
          controller.signal
        );
        const answer = result.answer || "The AI Agent did not return an answer.";
        if (conversationIdRef.current === activeId) {
          setAssistantText(assistantClientId, answer);
          setActiveSources(Array.isArray(result.sources) ? result.sources : []);
          setActiveTools(Array.isArray(result.toolsUsed) ? result.toolsUsed : []);
          await loadHistory(activeId);
        }
      } else if (selectedDocumentId !== "all") {
        await saveMessage(activeId, "USER", userQuestion);
        const result = await askQuestionByFile(userQuestion, selectedDocumentId, controller.signal);
        const answer = result.answer || "No answer was returned for this document.";
        await saveMessage(activeId, "ASSISTANT", answer);
        setAssistantText(assistantClientId, answer);
        await loadHistory(activeId);
      } else if (responseMode === "standard") {
        const result = await askQuestion(activeId, userQuestion, controller.signal);
        const answer = result.answer || "No answer was returned.";
        setAssistantText(assistantClientId, answer);
        setActiveSources(Array.isArray(result.sources) ? result.sources : []);
        await loadHistory(activeId);
      } else {
        abortControllerRef.current = controller;
        await streamQuestion(
          activeId,
          userQuestion,
          (chunk) => {
            streamedAnswer += chunk;
            if (conversationIdRef.current === activeId) {
              setAssistantText(assistantClientId, streamedAnswer);
            }
          },
          controller.signal
        );

        if (!streamedAnswer.trim()) {
          throw new Error("The stream ended without returning an answer.");
        }
        if (conversationIdRef.current === activeId) {
          await loadHistory(activeId);
        }
      }
    } catch (error) {
      if (error.name === "AbortError") {
        if (streamedAnswer.trim()) {
          try {
            await saveMessage(activeId, "USER", userQuestion);
            await saveMessage(activeId, "ASSISTANT", streamedAnswer);
            if (conversationIdRef.current === activeId) await loadHistory(activeId);
          } catch (saveError) {
            console.error("Could not save the stopped response:", saveError);
          }
        } else if (conversationIdRef.current === activeId) {
          try {
            await loadHistory(activeId);
          } catch {
            // Keep the visible stopped state if history cannot be reloaded.
          }
        }
        if (conversationIdRef.current === activeId) {
          setAssistantText(
            assistantClientId,
            streamedAnswer.trim()
              ? `${streamedAnswer}\n\n[Generation stopped]`
              : "Generation stopped."
          );
          setNotice("Generation stopped.");
        }
      } else {
        console.error("Chat request failed:", error);
        if (conversationIdRef.current === activeId) {
          setAssistantText(assistantClientId, `Sorry, something went wrong: ${error.message}`);
          setNotice(error.message);
        }
      }
    } finally {
      if (abortControllerRef.current === controller) abortControllerRef.current = null;
      if (conversationIdRef.current === activeId) setLoading(false);
    }
  };

  const regenerateLastAnswer = async () => {
    if (loading || !conversationId) return;
    const lastAssistantIndex = messages.map((item) => item.role).lastIndexOf("ASSISTANT");
    if (lastAssistantIndex < 0) return;
    const lastAssistant = messages[lastAssistantIndex];
    const lastUser = [...messages.slice(0, lastAssistantIndex)]
      .reverse()
      .find((item) => item.role === "USER");
    if (!lastUser?.content) return;

    try {
      // Remove the previous saved pair before asking again, avoiding duplicate turns in history.
      if (lastAssistant.id) await deleteMessage(lastAssistant.id);
      if (lastUser.id) await deleteMessage(lastUser.id);
      const remaining = await getConversationMessages(conversationId);
      setMessages(remaining);
      setActiveSources([]);
      setEvaluation(null);
      setCitationCheck(null);
      await sendMessage(lastUser.content);
    } catch (error) {
      setNotice(`Could not regenerate the answer: ${error.message}`);
    }
  };

  const stopGeneration = () => {
    abortCurrentRequest();
  };

  const handleUpload = async (event) => {
    const files = Array.from(event.target.files || []);
    event.target.value = "";
    if (files.length === 0) return;

    const invalidNames = files
      .filter((file) => !file.name.toLowerCase().endsWith(".pdf"))
      .map((file) => file.name);
    const validFiles = files.filter((file) => file.name.toLowerCase().endsWith(".pdf"));

    setUploading(true);
    setUploadMessage("");
    const completed = [];
    const failed = [];

    for (const file of validFiles) {
      try {
        const result = await uploadPdf(file);
        completed.push(`${result.filename || file.name} (${result.storedChunks ?? result.totalChunks ?? "stored"} chunks)`);
      } catch (error) {
        failed.push(`${file.name}: ${error.message}`);
      }
    }

    try {
      setDocuments(await getDocuments());
    } catch (error) {
      failed.push(`Could not refresh the document list: ${error.message}`);
    }

    const messagesForUser = [];
    if (completed.length) messagesForUser.push(`Uploaded: ${completed.join(", ")}`);
    if (invalidNames.length) messagesForUser.push(`Not PDFs: ${invalidNames.join(", ")}`);
    if (failed.length) messagesForUser.push(`Errors: ${failed.join(" | ")}`);
    setUploadMessage(messagesForUser.join(". ") || "No files selected.");
    setUploading(false);
  };

  const handleDeleteDocument = async (documentId, filename) => {
    if (!window.confirm(`Delete ${filename || "this PDF"} from the assistant?`)) return;
    try {
      await deleteDocument(documentId);
      setDocuments((previous) => previous.filter((item) => item.documentId !== documentId));
      if (selectedDocumentId === documentId) setSelectedDocumentId("all");
      setUploadMessage(`${filename || "Document"} deleted from the document store.`);
    } catch (error) {
      setNotice(`Could not delete document: ${error.message}`);
    }
  };

  const handleDeleteConversation = async (id) => {
    if (!window.confirm("Delete this conversation and its messages?")) return;
    try {
      if (id === conversationIdRef.current) {
        abortCurrentRequest();
        setLoading(false);
      }
      await deleteConversation(id);
      const remaining = await getConversations();
      const sorted = [...remaining].sort((a, b) => {
        const first = dateValue(a.createdAt)?.getTime() || 0;
        const second = dateValue(b.createdAt)?.getTime() || 0;
        return second - first;
      });
      setConversations(sorted);

      if (id === conversationIdRef.current) {
        if (sorted.length > 0) {
          await selectConversation(sorted[0].conversationId);
        } else {
          conversationIdRef.current = null;
          setConversationId(null);
          setMessages([]);
          setActiveSources([]);
          setActiveTools([]);
          setEvaluation(null);
        }
      }
    } catch (error) {
      setNotice(`Could not delete conversation: ${error.message}`);
    }
  };

  const handleClearHistory = async () => {
    if (!conversationId) return;
    if (!window.confirm("Clear all messages from this conversation? The conversation itself will remain.")) return;
    try {
      await clearConversationMessages(conversationId);
      setMessages([]);
      setActiveSources([]);
      setEvaluation(null);
      setCitationCheck(null);
      setNotice("Conversation history cleared.");
    } catch (error) {
      setNotice(`Could not clear chat history: ${error.message}`);
    }
  };

  const handleSearchMessages = async (event) => {
    event?.preventDefault();
    if (!conversationId || !searchText.trim()) {
      setSearchResults(null);
      return;
    }
    setSearching(true);
    try {
      const results = await searchConversationMessages(conversationId, searchText.trim());
      setSearchResults(results);
    } catch (error) {
      setNotice(`Message search failed: ${error.message}`);
    } finally {
      setSearching(false);
    }
  };

  const jumpToMessage = (messageId) => {
    setSearchResults(null);
    requestAnimationFrame(() => {
      document.getElementById(`message-${messageId}`)?.scrollIntoView({
        behavior: "smooth",
        block: "center",
      });
    });
  };

  const beginEditMessage = (message) => {
    if (!message.id) return;
    setEditingMessageId(message.id);
    setEditDraft(message.content || "");
  };

  const saveEditedMessage = async (messageId) => {
    if (!editDraft.trim()) return;
    try {
      await updateMessage(messageId, editDraft.trim());
      await loadHistory(conversationId);
      setEditingMessageId(null);
      setEditDraft("");
    } catch (error) {
      setNotice(`Could not update message: ${error.message}`);
    }
  };

  const handleDeleteMessage = async (messageId) => {
    if (!messageId || !window.confirm("Delete this message?")) return;
    try {
      await deleteMessage(messageId);
      await loadHistory(conversationId);
    } catch (error) {
      setNotice(`Could not delete message: ${error.message}`);
    }
  };

  const handleEvaluate = async () => {
    const lastAssistantIndex = messages.map((item) => item.role).lastIndexOf("ASSISTANT");
    if (lastAssistantIndex < 0) {
      setNotice("There is no assistant response to evaluate yet.");
      return;
    }
    const lastAssistant = messages[lastAssistantIndex];
    const lastUser = [...messages.slice(0, lastAssistantIndex)]
      .reverse()
      .find((item) => item.role === "USER");
    if (!lastUser || !lastAssistant.content?.trim()) {
      setNotice("A complete question and answer are required for evaluation.");
      return;
    }

    setEvaluation({ loading: true });
    setCitationCheck(null);
    try {
      const result = await evaluateAnswer(lastUser.content, lastAssistant.content);
      setEvaluation(result);
    } catch (error) {
      setEvaluation(null);
      setNotice(`RAG evaluation failed: ${error.message}`);
    }
  };

  const handleVerifyCitations = async () => {
    const lastAssistant = [...messages].reverse().find((item) => item.role === "ASSISTANT");
    if (!lastAssistant?.content || activeSources.length === 0) {
      setNotice("Citation verification is available when the answer includes source metadata from PDF retrieval.");
      return;
    }
    try {
      const result = await verifyAnswerCitations(
        lastAssistant.content,
        activeSources.map((source) => source.sourceId)
      );
      setCitationCheck(result);
    } catch (error) {
      setNotice(`Citation check failed: ${error.message}`);
    }
  };

  const copyMessage = async (content) => {
    try {
      await navigator.clipboard.writeText(content || "");
      setNotice("Message copied to clipboard.");
    } catch {
      setNotice("Clipboard access was blocked by the browser.");
    }
  };

  const titleForConversation = (item) =>
    conversationTitles[item.conversationId] || conversationDate(item.createdAt);

  const hasAssistantAnswer = messages.some(
    (item) => item.role === "ASSISTANT" && item.content?.trim()
  );

  return (
    <div className="app-shell">
      <aside className={`sidebar ${menuOpen ? "" : "sidebar-collapsed"}`}>
        <div className="sidebar-brand">
          <div className="brand-mark"><Bot size={23} /></div>
          <div>
            <strong>Smart Assistant</strong>
            <span>Private AI workspace</span>
          </div>
        </div>

        <button className="new-chat-button" onClick={newChat}>
          <Plus size={17} /> New chat
        </button>

        <div className="sidebar-scroll">
          <section className="sidebar-section">
            <div className="sidebar-heading">WORKSPACE</div>
            <button className="sidebar-nav-item active" type="button">
              <MessageSquare size={17} /> AI Chat
            </button>
            <label className={`sidebar-nav-item upload-nav ${uploading ? "disabled" : ""}`}>
              <Upload size={17} />
              <span>{uploading ? "Uploading PDFs..." : "Upload PDFs"}</span>
              <input
                ref={fileInputRef}
                type="file"
                accept=".pdf,application/pdf"
                multiple
                onChange={handleUpload}
                disabled={uploading}
              />
            </label>
          </section>

          <section className="sidebar-section conversation-section">
            <div className="section-heading-row">
              <div className="sidebar-heading">CONVERSATIONS</div>
              <span className="count-pill">{conversations.length}</span>
            </div>
            {bootstrapping ? (
              <div className="sidebar-muted"><LoaderCircle size={14} className="spin" /> Loading chats...</div>
            ) : conversations.length === 0 ? (
              <div className="sidebar-empty">Your saved chats will appear here.</div>
            ) : (
              <div className="conversation-list">
                {conversations.map((item) => (
                  <div
                    className={`conversation-row ${item.conversationId === conversationId ? "selected" : ""}`}
                    key={item.conversationId}
                  >
                    <button
                      className="conversation-select"
                      type="button"
                      onClick={() => selectConversation(item.conversationId)}
                      title={titleForConversation(item)}
                    >
                      <MessageSquare size={15} />
                      <span>{titleForConversation(item)}</span>
                    </button>
                    <button
                      className="conversation-delete icon-only"
                      type="button"
                      title="Delete conversation"
                      aria-label="Delete conversation"
                      onClick={() => handleDeleteConversation(item.conversationId)}
                    >
                      <Trash2 size={14} />
                    </button>
                  </div>
                ))}
              </div>
            )}
          </section>

          <section className="sidebar-section documents-section">
            <div className="section-heading-row">
              <div className="sidebar-heading">PDF LIBRARY</div>
              <span className="count-pill">{documents.length}</span>
            </div>
            {uploadMessage && <div className="upload-status">{uploadMessage}</div>}
            {documents.length === 0 ? (
              <div className="sidebar-empty">Upload a PDF to start asking document questions.</div>
            ) : (
              <div className="document-list">
                {documents.map((document) => (
                  <div className="document-row" key={document.documentId}>
                    <FileText size={15} />
                    <span title={document.filename}>{document.filename}</span>
                    <button
                      className="icon-only"
                      type="button"
                      title="Delete PDF"
                      aria-label={`Delete ${document.filename}`}
                      onClick={() => handleDeleteDocument(document.documentId, document.filename)}
                    >
                      <Trash2 size={13} />
                    </button>
                  </div>
                ))}
              </div>
            )}
          </section>
        </div>

        <div className="sidebar-footer">
          <div className="footer-orb"><Sparkles size={15} /></div>
          <div><strong>Powered by Spring AI</strong><span>Ollama · Qdrant · MySQL</span></div>
        </div>
      </aside>

      <main className="main-panel">
        <header className="topbar">
          <div className="topbar-left">
            <button
              className="icon-button menu-toggle"
              onClick={() => setMenuOpen((open) => !open)}
              type="button"
              aria-label="Toggle sidebar"
            >
              <Menu size={20} />
            </button>
            <div className="topbar-title-wrap">
              <span className="topbar-eyebrow">WORKSPACE</span>
              <strong>{currentConversationTitle}</strong>
            </div>
          </div>

          <div className="topbar-actions">
            <form className="message-search" onSubmit={handleSearchMessages}>
              <Search size={15} />
              <input
                value={searchText}
                onChange={(event) => setSearchText(event.target.value)}
                onKeyDown={(event) => {
                  if (event.key === "Escape") setSearchResults(null);
                }}
                placeholder="Search this chat"
                aria-label="Search current conversation"
                disabled={!conversationId}
              />
              <button type="submit" disabled={!conversationId || !searchText.trim() || searching}>
                {searching ? <LoaderCircle size={14} className="spin" /> : <Search size={14} />}
              </button>
            </form>
            <div className="local-status"><span /> Local AI</div>
          </div>
        </header>

        {searchResults && (
          <div className="search-results-panel">
            <div className="search-results-heading">
              <strong>{searchResults.length} matching message{searchResults.length === 1 ? "" : "s"}</strong>
              <button className="icon-only" onClick={() => setSearchResults(null)} type="button" aria-label="Close search results"><X size={16} /></button>
            </div>
            {searchResults.length === 0 ? (
              <p>No messages matched that search.</p>
            ) : searchResults.map((item) => (
              <button className="search-result-item" type="button" key={item.id} onClick={() => jumpToMessage(item.id)}>
                <span>{item.role}</span>{(item.content || "").slice(0, 180)}
              </button>
            ))}
          </div>
        )}

        <section className="chat-toolbar">
          <div className="toolbar-select-group">
            <ToolbarDropdown
              label="ASK ABOUT"
              value={selectedDocumentId}
              icon={FileText}
              disabled={documents.length === 0}
              options={[
                { value: "all", label: "All uploaded PDFs" },
                ...documents.map((document) => ({
                  value: document.documentId,
                  label: document.filename,
                })),
              ]}
              onChange={setSelectedDocumentId}
            />

            <ToolbarDropdown
              label="ASSISTANT MODE"
              value={assistantMode}
              icon={Bot}
              disabled={loading}
              options={[
                { value: "rag", label: "Document RAG" },
                { value: "agent", label: "AI Agent · Tool calling" },
              ]}
              onChange={(value) => {
                setAssistantMode(value);
                setActiveSources([]);
                setActiveTools([]);
                setCitationCheck(null);
                setNotice("");
              }}
            />

            {assistantMode === "rag" && selectedDocumentId === "all" && (
              <ToolbarDropdown
                label="RESPONSE STYLE"
                value={responseMode}
                options={[
                  { value: "stream", label: "Streaming" },
                  { value: "standard", label: "Standard + sources" },
                ]}
                onChange={(value) => {
                  setResponseMode(value);
                  setActiveSources([]);
                  setCitationCheck(null);
                }}
              />
            )}
          </div>

          <div className="toolbar-spacer" />
          <div className="toolbar-actions-group">
            <button className="toolbar-button" type="button" onClick={regenerateLastAnswer} disabled={!hasAssistantAnswer || loading}>
              <Sparkles size={15} /> Regenerate
            </button>
            <button className="toolbar-button" type="button" onClick={handleEvaluate} disabled={!hasAssistantAnswer || loading}>
              <ListChecks size={15} /> Evaluate answer
            </button>
            <button className="toolbar-button danger-quiet" type="button" onClick={handleClearHistory} disabled={!conversationId || messages.length === 0 || loading}>
              <Trash2 size={15} /> Clear chat
            </button>
          </div>
        </section>

        <section className="chat-viewport">
          {!conversationId && !bootstrapping ? (
            <div className="welcome-card">
              <div className="welcome-symbol"><Bot size={34} /></div>
              <span className="welcome-kicker">YOUR PRIVATE AI WORKSPACE</span>
              <h1>What would you like to explore?</h1>
              <p>Create a conversation, upload one or more PDFs, and ask questions across your documents.</p>
              <button className="primary-button" type="button" onClick={newChat}><Plus size={17} /> Start a new chat</button>
            </div>
          ) : messages.length === 0 ? (
            <div className="welcome-card compact-welcome">
              <div className="welcome-symbol"><Sparkles size={31} /></div>
              <span className="welcome-kicker">READY WHEN YOU ARE</span>
              <h1>Ask your documents anything.</h1>
              <p>
                {assistantMode === "agent"
                  ? "The local AI Agent can answer general questions, discover uploaded PDFs, and search relevant passages with Spring AI tool calling."
                  : documents.length > 0
                    ? `${documents.length} PDF${documents.length === 1 ? " is" : "s are"} available. Ask across all PDFs or choose one from the document selector above.`
                    : "Upload PDFs from the sidebar, then ask questions grounded in their content."}
              </p>
              <div className="prompt-suggestions">
                <button type="button" onClick={() => setQuestion("Summarize the key points in my PDFs")}>Summarize my PDFs</button>
                <button type="button" onClick={() => setQuestion("What are the main topics covered in these documents?")}>Find main topics</button>
                <button type="button" onClick={() => setQuestion("Explain the proposed system")}>Explain a system</button>
              </div>
            </div>
          ) : (
            <div className="message-list">
              {messages.map((message, index) => {
                const messageKey = message.id ?? message.clientId ?? `${message.role}-${index}`;
                const isEditing = editingMessageId === message.id;
                const isLastAssistant = message.role === "ASSISTANT" &&
                  !messages.slice(index + 1).some((item) => item.role === "ASSISTANT");

                return (
                  <article
                    className={`chat-message ${message.role === "USER" ? "user-message" : "assistant-message"}`}
                    id={message.id ? `message-${message.id}` : undefined}
                    key={messageKey}
                  >
                    <div className={`message-avatar ${message.role === "USER" ? "user-avatar" : "assistant-avatar"}`}>
                      {message.role === "USER" ? <User size={17} /> : <Bot size={18} />}
                    </div>
                    <div className="message-body">
                      <div className="message-heading">
                        <strong>{message.role === "USER" ? "You" : "Assistant"}</strong>
                        <span>{messageTime(message.createdAt)}</span>
                        <div className="message-actions">
                          <button type="button" className="icon-only" title="Copy message" onClick={() => copyMessage(message.content)}><ClipboardCopy size={14} /></button>
                          {message.id && <button type="button" className="icon-only" title="Edit message" onClick={() => beginEditMessage(message)}><Pencil size={14} /></button>}
                          {message.id && <button type="button" className="icon-only danger-icon" title="Delete message" onClick={() => handleDeleteMessage(message.id)}><Trash2 size={14} /></button>}
                        </div>
                      </div>

                      {isEditing ? (
                        <div className="edit-message-box">
                          <textarea value={editDraft} onChange={(event) => setEditDraft(event.target.value)} rows={3} />
                          <div>
                            <button type="button" className="text-button" onClick={() => setEditingMessageId(null)}>Cancel</button>
                            <button type="button" className="small-primary" onClick={() => saveEditedMessage(message.id)}><Check size={14} /> Save edit</button>
                          </div>
                        </div>
                      ) : (
                        <p className="message-text">
                          {message.content || (loading && isLastAssistant ? <span className="thinking-inline"><span /> Generating response...</span> : "")}
                        </p>
                      )}

                      {isLastAssistant && activeTools.length > 0 && (
                        <div className="agent-tools-panel">
                          <strong><Bot size={13} /> Agent tools used</strong>
                          <span>{activeTools.join(" · ")}</span>
                        </div>
                      )}

                      {isLastAssistant && activeSources.length > 0 && (
                        <div className="sources-panel">
                          <div className="sources-title"><FileText size={14} /> Sources from retrieved PDFs</div>
                          {activeSources.map((source) => (
                            <div className="source-item" key={source.sourceId}>
                              <span>{source.sourceId}</span>
                              <strong>{source.filename}</strong>
                              <small>{source.pageNumber ? `Page ${source.pageNumber} · ` : ""}Chunk {source.chunkIndex}</small>
                            </div>
                          ))}
                          <button type="button" className="verify-button" onClick={handleVerifyCitations}>
                            <CheckCircle2 size={14} /> Verify citations
                          </button>
                          {citationCheck && (
                            <div className={`citation-result ${citationCheck.allCitationsValid ? "valid" : "invalid"}`}>
                              {citationCheck.allCitationsValid ? "All detected citations are valid." : `Invalid citations: ${(citationCheck.invalidCitations || []).join(", ") || "None"}`}
                            </div>
                          )}
                        </div>
                      )}
                    </div>
                  </article>
                );
              })}
              <div ref={chatEndRef} />
            </div>
          )}

          {evaluation && (
            <div className="evaluation-card">
              <div className="evaluation-header">
                <div><ListChecks size={17} /><strong>RAG answer evaluation</strong></div>
                <button className="icon-only" type="button" onClick={() => setEvaluation(null)} aria-label="Close evaluation"><X size={15} /></button>
              </div>
              {evaluation.loading ? (
                <div className="evaluation-loading"><LoaderCircle size={16} className="spin" /> Evaluating answer with the local model...</div>
              ) : (
                <div className="evaluation-scores">
                  <div><span>Relevance</span><strong>{evaluation.relevance ?? "—"}/5</strong></div>
                  <div><span>Groundedness</span><strong>{evaluation.groundedness ?? "—"}/5</strong></div>
                  <div><span>Completeness</span><strong>{evaluation.completeness ?? "—"}/5</strong></div>
                  <div className="average-score"><span>Average</span><strong>{evaluation.averageScore ?? "—"}/5</strong></div>
                </div>
              )}
            </div>
          )}
        </section>

        {notice && (
          <div className="notice-bar" role="status">
            <AlertCircle size={15} /><span>{notice}</span>
            <button type="button" className="icon-only" onClick={() => setNotice("")} aria-label="Dismiss message"><X size={14} /></button>
          </div>
        )}

        <footer className="composer-area">
          <div className="composer-box">
            <textarea
              rows={1}
              value={question}
              onChange={(event) => setQuestion(event.target.value)}
              onKeyDown={(event) => {
                if (event.key === "Enter" && !event.shiftKey) {
                  event.preventDefault();
                  sendMessage();
                }
              }}
              placeholder={conversationId ? "Message your assistant..." : "Start a new chat to begin..."}
              disabled={!conversationId || loading}
              aria-label="Message input"
            />
            <div className="composer-actions">
              <button type="button" className="composer-icon" title="Upload PDF" onClick={() => fileInputRef.current?.click()} disabled={uploading}>
                <Upload size={18} />
              </button>
              {loading ? (
                assistantMode === "agent" ? (
                  <button type="button" className="stop-button" disabled title="The current agent tool-calling request cannot be stopped from the browser">
                    <LoaderCircle size={17} className="spin" /> Agent working
                  </button>
                ) : (
                  <button type="button" className="stop-button" onClick={stopGeneration} title="Stop generation">
                    <StopCircle size={17} /> Stop
                  </button>
                )
              ) : (
                <button
                  type="button"
                  className="send-button"
                  onClick={sendMessage}
                  disabled={!question.trim() || !conversationId}
                  title="Send message"
                >
                  <Send size={17} />
                </button>
              )}
            </div>
          </div>
          <div className="composer-hint">
            <span>Enter to send · Shift + Enter for a new line</span>
            <span>{assistantMode === "agent" ? "Agent tools: PDF list + semantic search · Local Ollama" : "Responses are generated locally with Ollama"}</span>
          </div>
        </footer>
      </main>
    </div>
  );
}

export default App;
