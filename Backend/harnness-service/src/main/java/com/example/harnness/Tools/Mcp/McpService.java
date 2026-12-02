package com.example.harnness.Tools.Mcp;

import java.util.List;

import org.springframework.stereotype.Service;

import com.example.harnness.Tools.Mcp.Contracts.McpInputDto;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class McpService {

    private final McpPool mcpPool;

    public void createUser(String user) {
        mcpPool.createUser(user);
    }

    public void deleteUser(String user) {
        mcpPool.deleteUser(user);
    }

    public void addLocalMcp(String user, McpInputDto input) {
        if (input == null) {
            throw new IllegalArgumentException("MCP input cannot be null");
        }

        mcpPool.addLocalMcp(user, input);
    }

    public void addAllLocalMcp(String user, List<McpInputDto> inputs) {
        mcpPool.addAllLocalMcp(user, inputs);
    }

    public void startLocalMcp(String user, String mcpName) {
        mcpPool.startLocalMcp(user, mcpName);
    }
}
