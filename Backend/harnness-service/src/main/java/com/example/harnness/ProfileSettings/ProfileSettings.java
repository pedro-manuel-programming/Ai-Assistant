package com.example.harnness.ProfileSettings;

import com.example.harnness.ProfileSettings.Chat.Chat;
import com.example.harnness.ProfileSettings.GlobalContext.GlobalContext;
import com.example.harnness.ProfileSettings.LabPath.LabPath;
import com.example.harnness.ProfileSettings.Skill.Skill;
import com.example.harnness.ProfileSettings.SystemPrompt.SystemPrompt;
import com.example.harnness.Tools.Mcp.McpStorage.Mcp;
import com.example.harnness.Tools.Native.NativeTool;
import com.example.harnness.User.User;
import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.validation.constraints.NotBlank;
import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(
        name = "profile_settings",
        uniqueConstraints = {
            @UniqueConstraint(
                    name = "uk_profile_settings_user_name",
                    columnNames = {"user_id", "name"})
        })
@Getter
@Setter
@NoArgsConstructor
public class ProfileSettings {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    @Column(nullable = false)
    private String name;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "documents_url_uploader", length = 2048)
    @JsonProperty("documents_url_uploader")
    @JsonAlias("documentsUrlUploader")
    private String documentsUrlUploader;

    @Column(name = "documents_url_downloader", length = 2048)
    @JsonProperty("documents_url_downloader")
    @JsonAlias("documentsUrlDownloader")
    private String documentsUrlDownloader;

    @Column(name = "chat_name_nominator", length = 512)
    @JsonProperty("chat_name_nominator")
    @JsonAlias("chatNameNominator")
    private String chatNameNominator;

    @Column(name = "default_context_decision_pruning")
    @JsonProperty("default_context_decision_pruning")
    @JsonAlias("defaultContextDecisionPruning")
    private Boolean defaultContextDecisionPruning = false;

    @Column(name = "default_tool_decision_pruning")
    @JsonProperty("default_tool_decision_pruning")
    @JsonAlias("defaultToolDecisionPruning")
    private Boolean defaultToolDecisionPruning = false;

    @Column(name = "default_skill_decision_pruning")
    @JsonProperty("default_skill_decision_pruning")
    @JsonAlias("defaultSkillDecisionPruning")
    private Boolean defaultSkillDecisionPruning = false;

    @Column(name = "default_context_decision_model", length = 255)
    @JsonProperty("default_context_decision_model")
    @JsonAlias("defaultContextDecisionModel")
    private String defaultContextDecisionModel = "typesafe/jev-1.14";

    @Column(name = "default_tool_decision_model", length = 255)
    @JsonProperty("default_tool_decision_model")
    @JsonAlias("defaultToolDecisionModel")
    private String defaultToolDecisionModel = "typesafe/jev-1.14";

    @Column(name = "default_decision_threshold")
    @JsonProperty("default_decision_threshold")
    @JsonAlias("defaultDecisionThreshold")
    private Double defaultDecisionThreshold = 0.50;

    @Column(name = "default_skill_decision_model", length = 255)
    @JsonProperty("default_skill_decision_model")
    @JsonAlias("defaultSkillDecisionModel")
    private String defaultSkillDecisionModel = "typesafe/jev-1.14";

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @JsonIgnore
    @ManyToMany(cascade = {CascadeType.PERSIST, CascadeType.MERGE})
    @JoinTable(
            name = "profile_settings_mcps",
            joinColumns = @JoinColumn(name = "profile_settings_id"),
            inverseJoinColumns = @JoinColumn(name = "mcp_id"))
    private List<Mcp> mcps = new ArrayList<>();

    @JsonIgnore
    @OneToOne(mappedBy = "profileSettings", cascade = CascadeType.ALL, orphanRemoval = true)
    private GlobalContext globalContext;

    @JsonIgnore
    @OneToMany(mappedBy = "profileSettings", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Chat> chats = new ArrayList<>();

    @JsonIgnore
    @OneToMany(mappedBy = "profileSettings", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<NativeTool> nativeTools = new ArrayList<>();

    @JsonIgnore
    @OneToMany(mappedBy = "profileSettings", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Skill> skills = new ArrayList<>();

    @JsonIgnore
    @OneToMany(mappedBy = "profileSettings", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<SystemPrompt> systemPrompts = new ArrayList<>();

    @JsonIgnore
    @OneToMany(mappedBy = "profileSettings", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<LabPath> paths = new ArrayList<>();
}
