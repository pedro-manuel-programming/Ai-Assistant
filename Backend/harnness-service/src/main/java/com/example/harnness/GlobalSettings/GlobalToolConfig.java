package com.example.harnness.GlobalSettings;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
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
        name = "global_tool_configs",
        uniqueConstraints =
                @UniqueConstraint(
                        name = "uk_global_tool_config_name",
                        columnNames = {"global_setting_id", "name"}))
@Getter
@Setter
@NoArgsConstructor
public class GlobalToolConfig {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    private String name;

    private String description;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "global_setting_id", nullable = false)
    private GlobalSetting globalSetting;

    @OneToMany(mappedBy = "toolConfig", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<GlobalToolSetting> settings = new ArrayList<>();
}
