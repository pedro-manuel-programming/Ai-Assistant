const STORAGE_KEY = "harnness-sdk-config";

export const createPersistentStore = (storage = globalThis.localStorage) => ({
  get() {
    if (!storage) return {};
    try {
      return JSON.parse(storage.getItem(STORAGE_KEY) || "{}");
    } catch {
      return {};
    }
  },

  set(values) {
    if (!storage) return;
    const next = { ...this.get(), ...values };
    storage.setItem(STORAGE_KEY, JSON.stringify(next));
  },

  clear() {
    storage?.removeItem(STORAGE_KEY);
  }
});

export { STORAGE_KEY };
