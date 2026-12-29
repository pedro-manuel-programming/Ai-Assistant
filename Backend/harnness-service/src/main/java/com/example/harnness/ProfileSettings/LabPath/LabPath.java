package com.example.harnness.ProfileSettings.LabPath;

import com.example.harnness.ProfileSettings.ProfileSettings;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(
        name = "lab_paths",
        uniqueConstraints =
                @UniqueConstraint(
                        name = "uk_lab_paths_lab_path",
                        columnNames = {"profile_settings_id", "path"}))
@Getter
@Setter
@NoArgsConstructor
public class LabPath {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    @Column(nullable = false, columnDefinition = "TEXT")
    private String path;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private PathPermission permission = PathPermission.BLOCKED;

    @NotNull
    @Column(nullable = false)
    private Boolean allowSubfolders = true;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "profile_settings_id", nullable = false)
    private ProfileSettings profileSettings;
}
