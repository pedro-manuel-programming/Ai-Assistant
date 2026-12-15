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

  getAccessToken() { return this.store.get().access_token || null; }

  getRefreshToken() { return this.store.get().refresh_token || null; }

  setTokens(tokens) {
    this.store.set({
      access_token: tokens.accessToken,
      refresh_token: tokens.refreshToken
    });
    if (typeof CustomEvent !== "undefined") {
      globalThis.dispatchEvent?.(new CustomEvent("harnness-auth-changed", { detail: { authenticated: true } }));
    }
    return tokens;
  }

  clearAuthentication() {
    this.store.set({ access_token: undefined, refresh_token: undefined });
    if (typeof CustomEvent !== "undefined") {
      globalThis.dispatchEvent?.(new CustomEvent("harnness-auth-changed", { detail: { authenticated: false } }));
    }
  }

  getIdentity() {
    const token = this.getAccessToken();
    if (!token) return null;
    try {
      const payload = JSON.parse(atob(token.split(".")[1].replace(/-/g, "+").replace(/_/g, "/")));
      return { id: Number(payload.sub), email: payload.email };
    } catch {
      return null;
    }
  }

  async authenticate(path, body) {
    const tokens = await this.request(path, { method: "POST", body, skipAuthRefresh: true });
    return this.setTokens(tokens);
  }

  async refreshAuthentication() {
    const refreshToken = this.getRefreshToken();
    if (!refreshToken) return null;
    if (this.refreshPending) return this.refreshPending;
    this.refreshPending = this.request("/auth/refresh", {
      method: "POST",
      body: { refreshToken },
      skipAuthRefresh: true
    }).then(tokens => this.getRefreshToken() === refreshToken ? this.setTokens(tokens) : null)
      .catch(error => {
        if (error.status === 401 && this.getRefreshToken() === refreshToken) this.clearAuthentication();
        throw error;
      }).finally(() => { this.refreshPending = null; });
    return this.refreshPending;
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

  async send(path, request, skipAuthRefresh = false) {
    const url = joinUrl(this.baseUrl, path);
    const headers = new Headers(request.headers);
    if (path.startsWith("/auth/")) {
      headers.delete("Authorization");
      return this.fetch(url, { ...request, headers });
    }
    const access = this.getAccessToken();
    if (!access || headers.has("Authorization")) return this.fetch(url, request);
    const identity = this.getIdentity();
    headers.set("Authorization", `Bearer ${access}`);
    const response = await this.fetch(url, { ...request, headers });
    if (response.status !== 401 || skipAuthRefresh || request.signal?.aborted) return response;
    if (this.getAccessToken() === access) {
      if (!this.getRefreshToken()) {
        this.clearAuthentication();
        return response;
      }
      await this.refreshAuthentication();
    }
    if (!identity || this.getIdentity()?.id !== identity.id) return response;
    headers.set("Authorization", `Bearer ${this.getAccessToken()}`);
    return this.fetch(url, { ...request, headers });
  }

  async request(path, { body, headers = {}, skipAuthRefresh = false, ...init } = {}) {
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

    const response = await this.send(path, request, skipAuthRefresh);
    if (!response.ok) throw await ApiError.fromResponse(response);
    if (response.status === 204) return undefined;
    const contentType = response.headers.get("content-type") || "";
    return contentType.includes("application/json")
      ? response.json()
      : response.text();
  }

  async *stream(path, { params, body, headers = {}, eventName, ...init } = {}) {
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

    const response = await this.send(withQuery(path, params), request);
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
          if (eventName && (event.match(/^event: *(.*)$/m)?.[1] || "message") !== eventName) continue;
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
    if (this.getAccessToken()) {
      const controller = new AbortController();
      const { signal } = controller;
      const listen = async () => {
        for await (const data of this.stream(path, { eventName, signal })) {
          if (!signal.aborted) onMessage?.(data);
        }
      };
      listen().catch(error => { if (!signal.aborted) onError?.(error); });
      return () => controller.abort();
    }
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
