import { LabDto } from "./LabDto.js";

const STORAGE_KEY = "harnness-user-data";

export class UserData {
  constructor({
    userId = 1,
    email = "test@example.com",
    storage = globalThis.localStorage
  } = {}) {
    this.storage = storage;
    const saved = this.read();
    this.userId = saved.userId ?? userId;
    this.email = saved.email ?? email;
    this.labs = (saved.labs || []).map(lab => new LabDto(lab));
    this.save();
  }

  getLabs() {
    return [...this.labs];
  }

  setIdentity(userId, email) {
    this.userId = userId;
    this.email = email;
    this.labs = [];
    this.save();
  }

  getDefaultLabId() {
    return this.labs.find(lab => lab.name?.toLowerCase() === "default")?.id ?? null;
  }

  addLab(lab) {
    const labDto = lab instanceof LabDto ? lab : new LabDto(lab);
    this.labs = [...this.labs, labDto];
    this.save();
    return labDto;
  }

  addChatToLab(labId, chat) {
    let updatedLab = null;
    this.labs = this.labs.map(lab => {
      if (lab.id !== labId) return lab;
      updatedLab = new LabDto({ ...lab, chats: [...lab.chats, chat] });
      return updatedLab;
    });
    this.save();
    return updatedLab;
  }

  replaceLabChats(labId, chats) {
    let updatedLab = null;
    this.labs = this.labs.map(lab => {
      if (lab.id !== labId) return lab;
      updatedLab = new LabDto({ ...lab, chats });
      return updatedLab;
    });
    this.save();
    return updatedLab;
  }

  updateLabSettings(profile) {
    const existing = this.labs.find(lab => lab.id === profile.id);
    if (!existing) throw new Error("Lab is no longer available");
    const updatedLab = new LabDto({ ...existing, ...profile, chats: existing.chats });
    this.labs = this.labs.map(lab => lab.id === profile.id ? updatedLab : lab);
    this.save();
    return updatedLab;
  }

  async loadLabs(api) {
    const users = await api.users.findAll();
    const user = users[0];

    this.userId = user.id;
    this.save();

    const profiles = await api.profileSettings.findAll(this.userId);
    this.labs = await Promise.all(profiles.map(async profile => {
      const lab = new LabDto(profile);
      lab.chats = await api.chats.findAll(this.userId, profile.id);
      return lab;
    }));
    this.save();
    return this.getLabs();
  }

  async loadChats(api, lab) {
    const chats = await api.chats.findAll(this.userId, lab.id);
    const updatedLab = new LabDto({ ...lab, chats });
    this.labs = this.labs.map(candidate => candidate.id === lab.id ? updatedLab : candidate);
    this.save();
    return chats;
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
      userId: this.userId,
      email: this.email,
      labs: this.labs
    }));
  }
}
