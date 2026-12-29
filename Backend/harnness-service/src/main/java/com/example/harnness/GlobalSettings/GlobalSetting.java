package com.example.harnness.GlobalSettings;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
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
        name = "global_settings",
        uniqueConstraints = @UniqueConstraint(name = "uk_global_setting_name", columnNames = "name"))
@Getter
@Setter
@NoArgsConstructor
public class GlobalSetting {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    private String name;

    private String description;

    @OneToMany(mappedBy = "globalSetting", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<GlobalToolConfig> toolConfigs = new ArrayList<>();
}
