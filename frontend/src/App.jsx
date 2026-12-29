import React, { useEffect, useRef, useState } from "react";
import {
  askQuestion,
  deleteDocument,
  getDocuments,
  getHistory,
  parseCitations,
  uploadDocument,
} from "./api.js";

export default function App() {
  const [documents, setDocuments] = useState([]);
  const [selectedIds, setSelectedIds] = useState([]);
  const [sessionId, setSessionId] = useState(() => localStorage.getItem("pdf-chat-session"));
  const [messages, setMessages] = useState([]);
  const [question, setQuestion] = useState("");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");
  const fileInput = useRef(null);

  async function refreshDocuments() {
    const items = await getDocuments();
    setDocuments(items);
    setSelectedIds((current) => {
      const valid = current.filter((id) => items.some((item) => item.id === id));
      return valid.length ? valid : items.map((item) => item.id);
    });
  }

  useEffect(() => {
    refreshDocuments().catch((reason) => setError(reason.message));
  }, []);

  useEffect(() => {
    if (!sessionId) {
      setMessages([]);
      return;
    }
    getHistory(sessionId)
      .then((items) => setMessages(items.map((item) => ({
        role: item.role.toLowerCase(),
        content: item.content,
        citations: parseCitations(item.citationsJson),
      }))))
      .catch((reason) => {
        setError(reason.message);
        setSessionId(null);
        localStorage.removeItem("pdf-chat-session");
      });
  }, [sessionId]);

  async function handleUpload(event) {
    const file = event.target.files?.[0];
    event.target.value = "";
    if (!file) return;
    setError("");
    setNotice("");
    setBusy(true);
    try {
      await uploadDocument(file);
      await refreshDocuments();
      setNotice(`“${file.name}” is ready to chat with.`);
    } catch (reason) {
      setError(reason.message);
    } finally {
      setBusy(false);
    }
  }

  async function handleDelete(document) {
    if (!window.confirm(`Delete “${document.filename}” and its indexed content?`)) return;
    setError("");
    try {
      await deleteDocument(document.id);
      await refreshDocuments();
      setNotice("Document deleted.");
    } catch (reason) {
      setError(reason.message);
    }
  }

  async function handleAsk(event) {
    event.preventDefault();
    const value = question.trim();
    if (!value || busy) return;
    setError("");
    setNotice("");
    setQuestion("");
    setMessages((current) => [...current, { role: "user", content: value, citations: [] }]);
    setBusy(true);
    try {
      const result = await askQuestion({
        sessionId: sessionId || undefined,
        question: value,
        documentIds: selectedIds,
      });
      if (result.sessionId !== sessionId) {
        localStorage.setItem("pdf-chat-session", result.sessionId);
        setSessionId(result.sessionId);
      }
      setMessages((current) => [
        ...current,
        { role: "assistant", content: result.answer, citations: result.citations },
      ]);
    } catch (reason) {
      setError(reason.message);
      setMessages((current) => current.slice(0, -1));
      setQuestion(value);
    } finally {
      setBusy(false);
    }
  }

  function startNewChat() {
    localStorage.removeItem("pdf-chat-session");
    setSessionId(null);
    setMessages([]);
    setError("");
  }

  function toggleDocument(id) {
    setSelectedIds((current) => current.includes(id)
      ? current.filter((selected) => selected !== id)
      : [...current, id]);
  }

  return (
    <main className="app-shell">
      <header className="topbar">
        <a className="brand" href="/" aria-label="PDF Chat home">
          <span className="brand-mark">P</span>
          <span>papertrail<span className="brand-dot">.</span></span>
        </a>
        <span className="topbar-note">Your documents, understood</span>
        <button className="button button-quiet" onClick={startNewChat}>New chat</button>
      </header>

      <div className="workspace">
        <aside className="sidebar">
          <div className="section-heading">
            <div>
              <p className="eyebrow">YOUR LIBRARY</p>
              <h1>Documents <span className="count">{documents.length}</span></h1>
            </div>
          </div>
          <button className="upload-button" onClick={() => fileInput.current?.click()} disabled={busy}>
            <span aria-hidden="true">＋</span> Upload a PDF
          </button>
          <input
            ref={fileInput}
            className="visually-hidden"
            type="file"
            accept="application/pdf,.pdf"
            onChange={handleUpload}
          />
          <p className="upload-hint">PDF only · Up to 20 MB</p>

          <div className="document-list">
            {documents.length === 0 ? (
              <div className="empty-library">
                <span className="empty-icon">▤</span>
                <strong>No documents yet</strong>
                <span>Upload a PDF to get started.</span>
              </div>
            ) : documents.map((document) => (
              <div className="document-row" key={document.id}>
                <input
                  type="checkbox"
                  checked={selectedIds.includes(document.id)}
                  onChange={() => toggleDocument(document.id)}
                  aria-label={`Include ${document.filename} in chat`}
                />
                <div className="file-icon">PDF</div>
                <div className="document-copy">
                  <span title={document.filename}>{document.filename}</span>
                  <small>{formatSize(document.sizeBytes)}</small>
                </div>
                <button
                  className="icon-button"
                  onClick={() => handleDelete(document)}
                  aria-label={`Delete ${document.filename}`}
                  title="Delete document"
                >×</button>
              </div>
            ))}
          </div>
          <div className="sidebar-footnote">
            <span className="status-dot" />
            Answers are grounded in selected sources
          </div>
        </aside>

        <section className="chat-panel" aria-label="Document chat">
          <div className="chat-header">
            <div>
              <p className="eyebrow">DOCUMENT ASSISTANT</p>
              <h2>Ask your documents</h2>
            </div>
            <span className="secure-label"><span>✳</span> Source-linked answers</span>
          </div>

          <div className="conversation">
            {messages.length === 0 ? (
              <div className="welcome">
                <div className="welcome-symbol">✳</div>
                <p className="eyebrow">A CLEARER WAY THROUGH YOUR FILES</p>
                <h3>What would you like<br />to understand?</h3>
                <p className="welcome-copy">
                  Choose one or more documents, then ask a question. Answers include page references
                  so you can verify the source.
                </p>
                <div className="suggestions">
                  {["Summarize the key points", "What are the main conclusions?"].map((prompt) => (
                    <button key={prompt} onClick={() => setQuestion(prompt)} disabled={documents.length === 0}>
                      {prompt}<span>↗</span>
                    </button>
                  ))}
                </div>
              </div>
            ) : (
              <div className="message-list">
                {messages.map((message, index) => (
                  <article className={`message ${message.role}`} key={`${index}-${message.role}`}>
                    <div className="message-avatar">{message.role === "assistant" ? "P" : "Y"}</div>
                    <div className="message-body">
                      <div className="message-label">{message.role === "assistant" ? "PAPERTRAIL" : "YOU"}</div>
                      <p>{message.content}</p>
                      {message.role === "assistant" && message.citations?.length > 0 && (
                        <div className="citations">
                          <div className="citation-heading">SOURCES</div>
                          {message.citations.map((citation, citationIndex) => (
                            <div className="citation" key={`${citation.documentId}-${citation.page}-${citationIndex}`}>
                              <span className="citation-page">p. {citation.page}</span>
                              <span>
                                <strong>{citation.documentName}</strong>
                                {citation.excerpt && <small>{citation.excerpt}</small>}
                              </span>
                            </div>
                          ))}
                        </div>
                      )}
                    </div>
                  </article>
                ))}
                {busy && <div className="thinking"><span /> Finding relevant passages…</div>}
              </div>
            )}
          </div>

          {(error || notice) && (
            <div className={error ? "alert alert-error" : "alert alert-success"} role="status">
              {error || notice}
              <button onClick={() => { setError(""); setNotice(""); }} aria-label="Dismiss">×</button>
            </div>
          )}

          <form className="composer" onSubmit={handleAsk}>
            <textarea
              value={question}
              onChange={(event) => setQuestion(event.target.value)}
              onKeyDown={(event) => {
                if (event.key === "Enter" && !event.shiftKey) {
                  event.preventDefault();
                  event.currentTarget.form.requestSubmit();
                }
              }}
              placeholder={documents.length ? "Ask a question about your documents…" : "Upload a PDF to begin…"}
              aria-label="Question"
              maxLength={4000}
              rows={2}
            />
            <div className="composer-footer">
              <span>{selectedIds.length} source{selectedIds.length === 1 ? "" : "s"} selected · Enter to send</span>
              <button type="submit" className="send-button" disabled={!question.trim() || busy || !selectedIds.length}>
                {busy ? "…" : "Ask"} <span aria-hidden="true">↑</span>
              </button>
            </div>
          </form>
          <p className="disclaimer">AI responses may be imperfect. Check the cited pages for important details.</p>
        </section>
      </div>
    </main>
  );
}

function formatSize(bytes) {
  if (bytes < 1024 * 1024) return `${Math.max(1, Math.round(bytes / 1024))} KB`;
  return `${(bytes / (1024 * 1024)).toFixed(1)} MB`;
}
