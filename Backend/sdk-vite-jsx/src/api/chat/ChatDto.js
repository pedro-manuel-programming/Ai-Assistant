export class ChatDto {
  constructor({ id = null, name = null, description = null, createdDate = null, pinned = false, contextDecisionPruning = null, context_decision_pruning = null, toolDecisionPruning = null, tool_decision_pruning = null, skillDecisionPruning = null, skill_decision_pruning = null, contextDecisionModel = null, toolDecisionModel = null, decisionThreshold = null, skillDecisionModel = null, ...rest } = {}) {
    this.id = id;
    this.name = name;
    this.description = description;
    this.createdDate = createdDate;
    this.pinned = pinned;
    this.contextDecisionPruning = contextDecisionPruning ?? context_decision_pruning;
    this.toolDecisionPruning = toolDecisionPruning ?? tool_decision_pruning;
    this.skillDecisionPruning = skillDecisionPruning ?? skill_decision_pruning;
    this.contextDecisionModel = contextDecisionModel;
    this.toolDecisionModel = toolDecisionModel;
    this.decisionThreshold = decisionThreshold;
    this.skillDecisionModel = skillDecisionModel;
    Object.assign(this, rest);
  }
}
