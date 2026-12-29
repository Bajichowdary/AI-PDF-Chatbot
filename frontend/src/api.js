const API_BASE = import.meta.env.VITE_API_BASE_URL || "http://localhost:8080/api";

async function request(path, options = {}) {
  const response = await fetch(`${API_BASE}${path}`, options);
  if (!response.ok) {
    const body = await response.json().catch(() => null);
    throw new Error(body?.message || `Request failed (${response.status})`);
  }
  if (response.status === 204) return null;
  return response.json();
}

export function getDocuments() {
  return request("/documents");
}

export function uploadDocument(file) {
  const data = new FormData();
  data.append("file", file);
  return request("/documents/upload", { method: "POST", body: data });
}

export function deleteDocument(id) {
  return request(`/documents/${id}`, { method: "DELETE" });
}

export function askQuestion({ sessionId, question, documentIds }) {
  return request("/chat/ask", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ sessionId, question, documentIds }),
  });
}

export function getHistory(sessionId) {
  return request(`/chat/history/${sessionId}`);
}

export function parseCitations(value) {
  if (Array.isArray(value)) return value;
  return JSON.parse(value || "[]");
}
