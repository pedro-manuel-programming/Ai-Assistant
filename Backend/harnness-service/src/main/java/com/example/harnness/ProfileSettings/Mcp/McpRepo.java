package com.example.harnness.ProfileSettings.Mcp;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

import com.example.harnness.ProfileSettings.Mcp.enums.McpLoadPolicy;

public interface McpRepo extends JpaRepository<Mcp, Long> {
    List<Mcp> findDistinctByEnabledTrueAndLoadPolicy(McpLoadPolicy loadPolicy);
}
