package com.example.harnness.Tools.Mcp.McpStorage.Tools;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface McpToolRepo extends JpaRepository<McpTool, Long> {
    List<McpTool> findAllByMcp_Id(Long mcpId);

    Optional<McpTool> findByMcp_IdAndName(Long mcpId, String name);
}
