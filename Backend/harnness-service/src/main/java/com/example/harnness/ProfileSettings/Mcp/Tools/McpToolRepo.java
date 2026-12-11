package com.example.harnness.ProfileSettings.Mcp.Tools;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

import com.example.harnness.ProfileSettings.Mcp.Mcp;

public interface McpToolRepo extends JpaRepository<McpTool, Long> {
    List<McpTool> findAllByMcp_Id(Long mcpId);
    Optional<McpTool> findByMcp_IdAndName(Long mcpId, String name);
}
