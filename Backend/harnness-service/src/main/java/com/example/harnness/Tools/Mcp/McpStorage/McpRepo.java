package com.example.harnness.Tools.Mcp.McpStorage;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.harnness.Tools.Mcp.McpStorage.enums.McpLoadPolicy;

import java.util.List;

public interface McpRepo extends JpaRepository<Mcp, Long> {
    List<Mcp> findDistinctByEnabledTrueAndLoadPolicy(McpLoadPolicy loadPolicy);
}
