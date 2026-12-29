package com.example.harnness.Tools.Mcp.McpStorage.Tools;

import com.example.harnness.Tools.Mcp.McpStorage.Mcp;
import com.example.harnness.Tools.Mcp.McpStorage.McpRepo;
import com.example.harnness.Tools.Mcp.McpToolNameParser;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class McpToolService {

    private final McpToolRepo mcpToolRepo;
    private final McpRepo mcpRepo;

    @Transactional(readOnly = true)
    public List<McpTool> findAll(Long mcpId) {
        return mcpToolRepo.findAllByMcp_Id(mcpId);
    }

    @Transactional(readOnly = true)
    public McpTool findByName(Long mcpId, String name) {
        return mcpToolRepo.findAllByMcp_Id(mcpId).stream()
                .filter(tool -> name != null
                        && (name.equals(tool.getName())
                                || McpToolNameParser.providerSafe(tool.getName())
                                        .equals(name)))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Tool not found: " + name));
    }

    @Transactional
    public McpTool update(Long mcpId, Long toolId, McpTool input) {
        McpTool tool = mcpToolRepo
                .findById(toolId)
                .filter(candidate -> candidate.getMcp().getId().equals(mcpId))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Tool not found: " + toolId));
        tool.setName(input.getName());
        tool.setPermission(input.getPermission());
        return mcpToolRepo.save(tool);
    }

    @Transactional
    public McpTool save(McpTool tool) {
        return mcpToolRepo.save(tool);
    }

    @Transactional
    public void synchronize(Mcp mcp, Collection<String> discoveredNames) {
        Map<String, McpTool> existing = new HashMap<>();
        mcp.getTools().forEach(tool -> existing.put(tool.getName(), tool));

        mcp.getTools().removeIf(tool -> !discoveredNames.contains(tool.getName()));
        for (String name : discoveredNames) {
            if (!existing.containsKey(name)) {
                McpTool tool = new McpTool();
                tool.setName(name);
                tool.setMcp(mcp);
                mcp.getTools().add(tool);
            }
        }
        mcpRepo.save(mcp);
    }
}
