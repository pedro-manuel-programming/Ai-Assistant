export class LabPickerStore {
  constructor(api) {
    this.api = api;
    this.labsByUser = new Map();
  }

  listLabs(userId) {
    return [...(this.labsByUser.get(userId) || [])];
  }

  async loadLabs(userId) {
    const labs = await this.api.profileSettings.findAll(userId);
    this.labsByUser.set(userId, labs);
    return this.listLabs(userId);
  }

  async createLab(userId, lab) {
    const createdLab = await this.api.profileSettings.create(userId, lab);
    const labs = this.labsByUser.get(userId) || [];
    this.labsByUser.set(userId, [...labs, createdLab]);
    return createdLab;
  }

  clearUser(userId) {
    this.labsByUser.delete(userId);
  }
}
