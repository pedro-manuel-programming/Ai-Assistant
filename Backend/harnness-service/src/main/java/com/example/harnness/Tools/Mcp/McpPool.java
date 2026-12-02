package com.example.harnness.Tools.Mcp;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.ai.mcp.SyncMcpToolCallbackProvider;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.stereotype.Service;

import com.example.harnness.Tools.Mcp.Contracts.McpInputDto;

import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.ServerParameters;
import io.modelcontextprotocol.client.transport.StdioClientTransport;
import lombok.Getter;
import lombok.Setter;

@Service
@Getter
@Setter
public class McpPool {
    //Use & Registered Mcp
    private final Map<String, Map<String,McpInputDto> > localMcpPool = new ConcurrentHashMap<>();
    private final Map<String, Map<String,ToolCallback[]> > localMcpToolsPool = new ConcurrentHashMap<>();
    //private final Map<String, List<ServerParameters>> remoteMcpPool = new ConcurrentHashMap<>();

    public void createUser(String user) {
        validateUser(user);
        if (localMcpPool.putIfAbsent(user, new ConcurrentHashMap<>()) != null) {
            throw new IllegalArgumentException("User already exists: " + user);
        }
        localMcpToolsPool.put(user, new ConcurrentHashMap<>());
    }

    public void deleteUser(String user) {
        validateUser(user);
        if (localMcpPool.remove(user) == null) {
            throw new IllegalArgumentException("User does not exist: " + user);
        }
        localMcpToolsPool.remove(user);
    }

    public ServerParameters toLocalMcp(McpInputDto dto){
        validateMcp(dto);
        return ServerParameters.builder(dto.getBuilder())
        .args(dto.getArgs())
        .build();
    }

    public void addLocalMcp(String user, McpInputDto mcp){
        validateUser(user);
        validateMcp(mcp);
        Map<String,McpInputDto> userMcps = localMcpPool.get(user);
        if (userMcps == null) {
            throw new IllegalArgumentException("User does not exist: " + user);
        }
        userMcps.put(mcp.getName(), mcp);
    }

    public void addAllLocalMcp(String user, List<McpInputDto> mcpList){
        if (mcpList == null) {
            throw new IllegalArgumentException("MCP list cannot be null");
        }
        for (McpInputDto mcpInputDto : mcpList) {
            addLocalMcp(user, mcpInputDto);
        }
    }

    private void validateUser(String user) {
        if (user == null || user.isBlank()) {
            throw new IllegalArgumentException("User cannot be null or blank");
        }
    }

    public void startLocalMcp(String user, String mcpName){
        validateUser(user);
        if (mcpName == null || mcpName.isBlank()) {
            throw new IllegalArgumentException("MCP name cannot be null or blank");
        }

        Map<String, McpInputDto> userMcps = localMcpPool.get(user);
        if (userMcps == null) {
            throw new IllegalArgumentException("User does not exist: " + user);
        }

        McpInputDto mcp = userMcps.get(mcpName);
        if (mcp == null) {
            throw new IllegalArgumentException("MCP does not exist: " + mcpName);
        }

        ServerParameters server = toLocalMcp(mcp);

        StdioClientTransport transport = new StdioClientTransport(server);

        McpSyncClient client = McpClient.sync(transport)
                .requestTimeout(Duration.ofSeconds(30))
                .build();

        client.initialize();

        SyncMcpToolCallbackProvider provider = new SyncMcpToolCallbackProvider(client);

        ToolCallback[] tools = provider.getToolCallbacks();

        localMcpToolsPool.computeIfAbsent(user, ignored -> new ConcurrentHashMap<>())
                .put(mcpName, tools);
    }

    private void validateMcp(McpInputDto mcp) {
        if (mcp == null) {
            throw new IllegalArgumentException("MCP cannot be null");
        }
        if (mcp.getName() == null || mcp.getName().isBlank()) {
            throw new IllegalArgumentException("MCP name cannot be null or blank");
        }
        if (mcp.getBuilder() == null || mcp.getBuilder().isBlank()) {
            throw new IllegalArgumentException("MCP builder cannot be null or blank");
        }
    }
}
