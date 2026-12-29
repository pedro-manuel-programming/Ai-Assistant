import { useSyncExternalStore } from "react";
import type { McpApp } from "@harnness/sdk-vite-jsx";

export interface ChatMessageBlock {
  id: string;
  apps?: McpApp[];
  question: string;
  response: string;
  media?: Array<{ mediaType?: string; url?: string; data?: string; name?: string }>;
}

export interface ChatState {
  multimediaFiles: File[];
  messageText: string;
  isResponding: boolean;
  currentChat: ChatMessageBlock[];
}

let state: ChatState = { multimediaFiles: [], messageText: "", isResponding: false, currentChat: [] };
const listeners = new Set<() => void>();

export const chatStore = {
  get: () => state,
  set: (update: Partial<ChatState> | ((current: ChatState) => ChatState)) => {
    const next = typeof update === "function" ? update(state) : { ...state, ...update };
    if (next === state) return;
    state = next;
    listeners.forEach((listener) => listener());
  },
  subscribe: (listener: () => void) => { listeners.add(listener); return () => listeners.delete(listener); },
};

export function useChat() {
  return useSyncExternalStore(chatStore.subscribe, chatStore.get, chatStore.get);
}
