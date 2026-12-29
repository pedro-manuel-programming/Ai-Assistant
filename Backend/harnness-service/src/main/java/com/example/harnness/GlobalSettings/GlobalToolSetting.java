package com.example.harnness.GlobalSettings;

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
import java.util.HashMap;
import java.util.Map;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(
        name = "global_tool_settings",
        uniqueConstraints =
                @UniqueConstraint(
                        name = "uk_global_tool_setting_name",
                        columnNames = {"global_tool_config_id", "name"}))
@Getter
@Setter
@NoArgsConstructor
public class GlobalToolSetting {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    private String name;

    @Column(columnDefinition = "LONGTEXT")
    private String value;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private GlobalToolSettingType type = GlobalToolSettingType.STRING;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "JSON")
    private Map<String, Object> metadata = new HashMap<>();

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "global_tool_config_id", nullable = false)
    private GlobalToolConfig toolConfig;
}
