package com.example.harnness.Tools.Mcp.McpStorage.Tools;

import com.example.harnness.Tools.Mcp.McpStorage.Mcp;
import com.example.harnness.Tools.Mcp.McpStorage.enums.ToolPermission;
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
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(
        name = "tools",
        uniqueConstraints = {
            @UniqueConstraint(
                    name = "uk_tools_mcp_name",
                    columnNames = {"mcp_id", "name"})
        })
@Getter
@Setter
@NoArgsConstructor
public class McpTool {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    @Column(nullable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ToolPermission permission = ToolPermission.ASK;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "mcp_id", nullable = false)
    private Mcp mcp;
}
