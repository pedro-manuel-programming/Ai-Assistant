export class ProfileSettingsDto {
  constructor({ id = null, name = null, description = null, documents_url_uploader = null, documentsUrlUploader = null, documents_url_downloader = null, documentsUrlDownloader = null, chat_name_nominator = null, chatNameNominator = null, default_context_decision_pruning, defaultContextDecisionPruning, default_tool_decision_pruning, defaultToolDecisionPruning, default_skill_decision_pruning, defaultSkillDecisionPruning, default_context_decision_model, defaultContextDecisionModel, default_tool_decision_model, defaultToolDecisionModel, default_decision_threshold, defaultDecisionThreshold, default_skill_decision_model, defaultSkillDecisionModel, ...rest } = {}) {
    this.id = id;
    this.name = name;
    this.description = description;
    this.documentsUrlUploader = documents_url_uploader ?? documentsUrlUploader;
    this.documentsUrlDownloader = documents_url_downloader ?? documentsUrlDownloader;
    this.chatNameNominator = chat_name_nominator ?? chatNameNominator;
    this.defaultContextDecisionPruning = default_context_decision_pruning ?? defaultContextDecisionPruning ?? false;
    this.defaultToolDecisionPruning = default_tool_decision_pruning ?? defaultToolDecisionPruning ?? false;
    this.defaultSkillDecisionPruning = default_skill_decision_pruning ?? defaultSkillDecisionPruning ?? false;
    this.defaultContextDecisionModel = default_context_decision_model ?? defaultContextDecisionModel ?? "typesafe/jev-1.14";
    this.defaultToolDecisionModel = default_tool_decision_model ?? defaultToolDecisionModel ?? "typesafe/jev-1.14";
    this.defaultDecisionThreshold = default_decision_threshold ?? defaultDecisionThreshold ?? 0.50;
    this.defaultSkillDecisionModel = default_skill_decision_model ?? defaultSkillDecisionModel ?? "typesafe/jev-1.14";
    Object.assign(this, rest);
  }
}
