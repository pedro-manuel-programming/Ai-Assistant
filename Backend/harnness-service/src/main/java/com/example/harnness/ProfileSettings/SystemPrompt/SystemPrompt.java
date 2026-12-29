package com.example.harnness.ProfileSettings.SystemPrompt;

import com.example.harnness.ProfileSettings.ProfileSettings;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "system_prompts")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SystemPrompt {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "profile_settings_id", nullable = false, updatable = false)
    private ProfileSettings profileSettings;

    @Column(nullable = false)
    private String name;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(nullable = false, columnDefinition = "LONGTEXT")
    private String content;

    @Column(nullable = false, columnDefinition = "BOOLEAN DEFAULT TRUE")
    private boolean available;

    void setAvailable(boolean available) {
        this.available = available;
    }

    void update(String name, String description, String content) {
        this.name = name;
        this.description = description;
        this.content = content;
    }

    SystemPrompt(ProfileSettings lab, String name, String description, String content, boolean available) {
        this.profileSettings = lab;
        this.name = name;
        this.description = description;
        this.content = content;
        this.available = available;
    }
}
