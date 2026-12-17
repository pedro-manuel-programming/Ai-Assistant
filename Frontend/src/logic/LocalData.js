const STORAGE_KEY = "harnness-local-data";

export class LocalData {
  constructor({
    currentUserId,
    currentUserEmail,
    currentUserLab = null,
    currentChat = null,
    currentChatHistory = [],
    currentModel = null,
    recentModels = [],
    storage = globalThis.localStorage
  } = {}) {
    this.storage = storage;
    this.listeners = new Set();
    const saved = this.read();
    this.currentUserId = saved.currentUserId ?? currentUserId;
    this.currentUserEmail = saved.currentUserEmail ?? currentUserEmail;
    this.currentUserLab = saved.currentUserLab ?? currentUserLab;
    this.currentChat = saved.currentChat ?? currentChat;
    this.currentChatHistory = saved.currentChatHistory ?? currentChatHistory;
    this.chatSelectionToken = 0;
    this.currentModel = saved.currentModel ?? currentModel;
    this.recentModels = saved.recentModels ?? recentModels;
    this.save();
  }

  setCurrentUserLab(lab) {
    const labChanged = this.currentUserLab?.id !== lab?.id;
    this.currentUserLab = lab;
    if (labChanged) {
      this.currentChat = null;
      this.currentChatHistory = [];
      this.chatSelectionToken += 1;
    }
    this.save();
    this.notify();
  }

  setCurrentUserId(userId, email = this.currentUserEmail) {
    this.currentUserId = userId;
    this.currentUserEmail = email;
    this.save();
    this.notify();
  }

  changeCurrentChat(chat) {
    this.currentChat = null;
    this.currentChat = chat;
    this.currentChatHistory = [];
    this.chatSelectionToken += 1;
    this.save();
    this.notify();
  }

  updateCurrentChat(chat) {
    this.currentChat = chat;
    this.save();
    this.notify();
  }

  setCurrentChatHistory(history) {
    this.currentChatHistory = history || [];
    this.save();
    this.notify();
  }

  addChatHistoryRound(questionContent, responseContent, attachments = [], media = [], mcpApp = null, inputTokens = 0) {
    this.currentChatHistory = [...this.currentChatHistory, {
      question: { content: questionContent, attachments, inputTokens },
      response: responseContent || media.length || mcpApp ? { content: responseContent || "", media, mcp_app: mcpApp } : null
    }];
    this.save();
    this.notify();
  }

  updateLastChatHistoryResponse(responseContent, media = [], mcpApps = [], responseId = null, inputTokens = 0, outputTokens = 0) {
    const lastRound = this.currentChatHistory.at(-1);
    if (!lastRound) return;
    this.currentChatHistory = [
      ...this.currentChatHistory.slice(0, -1),
        { ...lastRound, question: { ...lastRound.question, inputTokens }, response: responseContent || media.length || mcpApps.length ? { content: responseContent || "", media, mcp_apps: mcpApps, responseId, outputTokens } : null }
    ];
    this.save();
    this.notify();
  }

  setCurrentModel(model) {
    this.currentModel = model;
    this.recentModels = model
      ? [model, ...this.recentModels.filter(candidate => candidate !== model)].slice(0, 5)
      : this.recentModels;
    this.save();
    this.notify();
  }

  subscribe(listener) {
    this.listeners.add(listener);
    return () => this.listeners.delete(listener);
  }

  notify() {
    this.listeners.forEach(listener => listener(this));
  }

  read() {
    if (!this.storage) return {};
    try {
      return JSON.parse(this.storage.getItem(STORAGE_KEY) || "{}");
    } catch {
      return {};
    }
  }

  save() {
    this.storage?.setItem(STORAGE_KEY, JSON.stringify({
      currentUserId: this.currentUserId,
      currentUserEmail: this.currentUserEmail,
      currentUserLab: this.currentUserLab,
      currentChat: this.currentChat,
      currentChatHistory: this.currentChatHistory,
      currentModel: this.currentModel,
      recentModels: this.recentModels
    }));
  }
}
