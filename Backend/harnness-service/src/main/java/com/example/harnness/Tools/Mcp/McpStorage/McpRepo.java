package com.example.harnness.Tools.Mcp.McpStorage;

import com.example.harnness.Tools.Mcp.McpStorage.enums.McpLoadPolicy;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface McpRepo extends JpaRepository<Mcp, Long> {
    List<Mcp> findDistinctByEnabledTrueAndLoadPolicy(McpLoadPolicy loadPolicy);
}
