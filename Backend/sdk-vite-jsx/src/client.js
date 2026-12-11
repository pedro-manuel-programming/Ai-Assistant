import { ApiError } from "./errors/index.js";
import { createPersistentStore } from "./store/persistentStore.js";

const joinUrl = (baseUrl, path) =>
  `${baseUrl.replace(/\/$/, "")}/${path.replace(/^\//, "")}`;

const withQuery = (path, params = {}) => {
  const query = new URLSearchParams();
  Object.entries(params).forEach(([key, value]) => {
    if (value !== undefined && value !== null) {
      if (Array.isArray(value)) value.forEach(item => query.append(key, item));
      else query.set(key, value);
    }
  });
  const encoded = query.toString();
  return encoded ? `${path}?${encoded}` : path;
};

export class HarnnessClient {

  constructor({ baseUrl, email, headers = {}, fetchImpl = globalThis.fetch, storage = globalThis.localStorage } = {}) {
    if (!fetchImpl) throw new Error("A fetch implementation is required");

    this.store = createPersistentStore(storage);
    const persisted = this.store.get();

    this.baseUrl = baseUrl || persisted.base_url || "http://localhost:8080";
    this.email = email || persisted.email;
    this.store.set({ base_url: this.baseUrl, ...(this.email ? { email: this.email } : {}) });
    this.headers = headers;
    this.fetch = fetchImpl.bind(globalThis);
  }

  setBaseUrl(baseUrl) {
    this.baseUrl = baseUrl;
    this.store.set({ base_url: baseUrl });
  }

  setEmail(email) {
    this.email = email;
    this.store.set({ email });
  }

  clearStoredConfig() {
    this.store.clear();
  }

  async request(path, { body, headers = {}, ...init } = {}) {
    const requestHeaders = { ...this.headers, ...headers };
    const request = { ...init, headers: requestHeaders };
    if (body !== undefined) {
      const isFormData = typeof FormData !== "undefined" && body instanceof FormData;
      if (isFormData) {
        request.body = body;
      } else {
        requestHeaders["Content-Type"] ??= "application/json";
        request.body = requestHeaders["Content-Type"].includes("json")
          ? JSON.stringify(body)
          : body;
      }
    }

    const response = await this.fetch(joinUrl(this.baseUrl, path), request);
    if (!response.ok) throw await ApiError.fromResponse(response);
    if (response.status === 204) return undefined;
    const contentType = response.headers.get("content-type") || "";
    return contentType.includes("application/json")
      ? response.json()
      : response.text();
  }

  async *stream(path, { params, body, headers = {}, ...init } = {}) {
    const requestHeaders = {
      ...this.headers,
      Accept: "text/event-stream",
      ...headers
    };
    const request = { ...init, headers: requestHeaders };
    if (body !== undefined) {
      const isFormData = typeof FormData !== "undefined" && body instanceof FormData;
      if (isFormData) {
        request.body = body;
      } else {
        requestHeaders["Content-Type"] ??= "application/json";
        request.body = requestHeaders["Content-Type"].includes("json")
          ? JSON.stringify(body)
          : body;
      }
    }

    const response = await this.fetch(
      joinUrl(this.baseUrl, withQuery(path, params)),
      request
    );
    if (!response.ok) throw await ApiError.fromResponse(response);
    if (!response.body) return;

    const reader = response.body.getReader();
    const decoder = new TextDecoder();
    let buffer = "";

    try {
      while (true) {
        const { value, done } = await reader.read();
        buffer += decoder.decode(value || new Uint8Array(), { stream: !done });
        const events = buffer.split(/\r?\n\r?\n/);
        buffer = events.pop() || "";

        for (const event of events) {
          const data = event
            .split(/\r?\n/)
            .filter(line => line.startsWith("data:"))
            .map(line => line.slice(5).trimStart())
            .join("\n");
          if (data && data !== "[DONE]") {
            try { yield JSON.parse(data); } catch { yield data; }
          }
        }

        if (done) break;
      }
    } finally {
      reader.releaseLock();
    }
  }

  get(path, params) {
    return this.request(withQuery(path, params));
  }

  post(path, body, params) {
    return this.request(withQuery(path, params), { method: "POST", body });
  }

  put(path, body, params) {
    return this.request(withQuery(path, params), { method: "PUT", body });
  }

  delete(path, params) {
    return this.request(withQuery(path, params), { method: "DELETE" });
  }

  subscribe(path, { onMessage, onError, eventName = "message", eventSourceImpl = globalThis.EventSource } = {}) {
    if (!eventSourceImpl) throw new Error("EventSource is required for SSE subscriptions");
    const source = new eventSourceImpl(joinUrl(this.baseUrl, path));
    source.addEventListener(eventName, event => onMessage?.(parseEventData(event.data), event));
    source.onerror = event => onError?.(event);
    return () => source.close();
  }
}

const parseEventData = data => {
  try { return JSON.parse(data); } catch { return data; }
};

export { withQuery };
