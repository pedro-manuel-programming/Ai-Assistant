package com.example.harnness.ProfileSettings.Chat;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import com.example.harnness.ProfileSettings.Chat.Call.Call;
import com.example.harnness.ProfileSettings.ProfileSettings;
import com.fasterxml.jackson.annotation.JsonIgnore;

import org.hibernate.annotations.CreationTimestamp;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotBlank;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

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

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "profile_settings_id", nullable = false)
    private ProfileSettings profileSettings;

    @JsonIgnore
    @OneToMany(mappedBy = "chat", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Call> calls = new ArrayList<>();
}
