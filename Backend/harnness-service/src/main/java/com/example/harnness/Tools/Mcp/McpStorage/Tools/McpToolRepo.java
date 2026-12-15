package com.example.harnness.Tools.Mcp.McpStorage.Tools;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.harnness.Tools.Mcp.McpStorage.Mcp;

import java.util.Optional;

public interface McpToolRepo extends JpaRepository<McpTool, Long> {
    List<McpTool> findAllByMcp_Id(Long mcpId);
    Optional<McpTool> findByMcp_IdAndName(Long mcpId, String name);
}
