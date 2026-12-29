package com.example.harnness.ProfileSettings.Chat;

import com.example.harnness.ProfileSettings.Chat.Call.Call;
import com.example.harnness.ProfileSettings.ProfileSettings;
import com.example.harnness.ProfileSettings.SystemPrompt.SystemPrompt;
import com.fasterxml.jackson.annotation.JsonIgnore;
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
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import jakarta.validation.constraints.NotBlank;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

@Entity
@Table(name = "chats")
@Getter
@Setter
@NoArgsConstructor
public class Chat {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    @Column(nullable = false)
    private String name;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(nullable = false)
    private boolean pinned = false;

    @Column(name = "context_decision_pruning")
    private Boolean contextDecisionPruning;

    @Column(name = "tool_decision_pruning")
    private Boolean toolDecisionPruning;

    @Column(name = "skill_decision_pruning")
    private Boolean skillDecisionPruning;

    @Column(name = "context_decision_model", length = 255)
    private String contextDecisionModel;

    @Column(name = "tool_decision_model", length = 255)
    private String toolDecisionModel;

    @Column(name = "decision_threshold")
    private Double decisionThreshold;

    @Column(name = "skill_decision_model", length = 255)
    private String skillDecisionModel;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdDate;

    @Transient
    private Instant lastActivityDate;

    @Transient
    private String lastQuestion;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "profile_settings_id", nullable = false)
    private ProfileSettings profileSettings;

    @JsonIgnore
    @OneToMany(mappedBy = "chat", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Call> calls = new ArrayList<>();

    public void refreshLastCallSummary() {
        Call lastCall = calls.stream()
                .filter(call -> call.getCreatedDate() != null)
                .max(java.util.Comparator.comparing(Call::getCreatedDate))
                .orElse(null);
        lastActivityDate = lastCall == null ? null : lastCall.getCreatedDate();
        lastQuestion = lastCall == null || lastCall.getQuestion() == null
                ? null
                : lastCall.getQuestion().getContent();
    }

    @JsonIgnore
    @ManyToMany
    @JoinTable(
            name = "chat_system_prompts",
            joinColumns = @JoinColumn(name = "chat_id"),
            inverseJoinColumns = @JoinColumn(name = "system_prompt_id"))
    private Set<SystemPrompt> systemPrompts = new HashSet<>();
}
