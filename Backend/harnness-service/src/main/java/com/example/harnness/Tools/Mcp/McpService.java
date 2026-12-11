package com.example.harnness.Tools.Mcp;

import java.util.List;

import org.springframework.stereotype.Service;

import com.example.harnness.Tools.Mcp.Contracts.McpInputDto;
import com.example.harnness.Tools.Mcp.Contracts.RemoteMcpInputDto;

import lombok.RequiredArgsConstructor;

@Service("runtimeMcpService")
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

    public void addRemoteMcp(String user, RemoteMcpInputDto input) {
        if (input == null) {
            throw new IllegalArgumentException("Remote MCP input cannot be null");
        }
        mcpPool.addRemoteMcp(user, input);
    }

    public void startLocalMcp(String user, String mcpName) {
        mcpPool.startLocalMcp(user, mcpName);
    }

    public void startRemoteMcp(String user, String mcpName) {
        mcpPool.startRemoteMcp(user, mcpName);
    }

    public void assignRemoteMcpToProfile(String user, String profile, String mcpName) {
        mcpPool.assignRemoteMcpToProfile(user, profile, mcpName);
    }

    public void assignLocalMcpToProfile(String user, String profile, String mcpName) {
        mcpPool.assignLocalMcpToProfile(user, profile, mcpName);
    }
}
