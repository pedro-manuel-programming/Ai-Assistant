package com.example.harnness.Tools.Mcp.McpStorage;

import java.util.Map;
import java.util.List;
import java.util.ArrayList;

import com.example.harnness.ProfileSettings.ProfileSettings;
import com.example.harnness.Tools.Mcp.McpStorage.Tools.McpTool;
import com.example.harnness.Tools.Mcp.McpStorage.enums.McpEnvironment;
import com.example.harnness.Tools.Mcp.McpStorage.enums.McpLoadPolicy;
import com.fasterxml.jackson.annotation.JsonIgnore;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.OneToMany;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotBlank;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "mcps")
@Getter
@Setter
@NoArgsConstructor
public class Mcp {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    @Column(nullable = false)
    private String name;

    @NotBlank
    @Column(nullable = false)
    private String type;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "JSON")
    private Map<String, Object> arguments;

    @Enumerated(EnumType.STRING)
    @Column(name = "load_policy", nullable = false)
    private McpLoadPolicy loadPolicy = McpLoadPolicy.LAZY;

    @Column(nullable = false)
    private boolean enabled = true;

    @Column(name = "restart_on_failure", nullable = false)
    private boolean restartOnFailure = false;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private McpEnvironment environment = McpEnvironment.LOCAL;

    @JsonIgnore
    @OneToMany(mappedBy = "mcp", cascade = jakarta.persistence.CascadeType.ALL, orphanRemoval = true)
    private List<McpTool> tools = new ArrayList<>();

    @JsonIgnore
    @ManyToMany(mappedBy = "mcps")
    private List<ProfileSettings> profileSettings = new java.util.ArrayList<>();
}
