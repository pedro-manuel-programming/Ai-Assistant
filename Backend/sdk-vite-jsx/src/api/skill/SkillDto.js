export class SkillDto {
  constructor({ id = null, name = null, description = null, content = "", profileSettingsId = null, profileName = null } = {}) {
    this.id = id;
    this.name = name;
    this.description = description;
    this.content = content;
    this.profileSettingsId = profileSettingsId;
    this.profileName = profileName;
  }
}
