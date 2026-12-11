package com.example.harnness.Tools.Mcp;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.ArrayList;
import java.util.concurrent.ConcurrentHashMap;
import java.net.http.HttpRequest;
import java.util.function.Consumer;
import java.util.concurrent.atomic.AtomicReference;

import org.springframework.ai.mcp.SyncMcpToolCallbackProvider;
import org.springframework.ai.mcp.McpToolNamePrefixGenerator;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.stereotype.Service;

import com.example.harnness.Tools.Mcp.Contracts.McpInputDto;
import com.example.harnness.Tools.Mcp.Contracts.RemoteMcpInputDto;
import com.example.harnness.Tools.Mcp.Contracts.RemoteMcpTransport;
import com.example.harnness.ProfileSettings.Mcp.Mcp;

import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.ServerParameters;
import io.modelcontextprotocol.client.transport.StdioClientTransport;
import io.modelcontextprotocol.client.transport.HttpClientSseClientTransport;
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import io.modelcontextprotocol.spec.McpClientTransport;
import io.modelcontextprotocol.spec.McpSchema;
import io.modelcontextprotocol.json.jackson.JacksonMcpJsonMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import jakarta.annotation.PreDestroy;

@Service
@Getter
@Setter
@RequiredArgsConstructor
public class McpPool {
    //User & Registered Mcp
    private final Map<String, Map<String,McpInputDto> > localMcpPool = new ConcurrentHashMap<>();
    private final Map<String, Map<String,ToolCallback[]> > localMcpToolsPool = new ConcurrentHashMap<>();
    private final Map<String, Map<String, McpSyncClient>> localMcpClientsPool = new ConcurrentHashMap<>();
    private final Map<String, Map<String, RemoteMcpInputDto>> remoteMcpPool = new ConcurrentHashMap<>();
    private final Map<String, Map<String, ToolCallback[]>> remoteMcpToolsPool = new ConcurrentHashMap<>();
    private final Map<String, Map<String, McpSyncClient>> remoteMcpClientsPool = new ConcurrentHashMap<>();
    private final com.example.harnness.ProfileSettings.Mcp.McpService profileMcpService;

    public void createUser(String user) {
        validateUser(user);
        if (localMcpPool.putIfAbsent(user, new ConcurrentHashMap<>()) != null) {
            throw new IllegalArgumentException("User already exists: " + user);
        }
        localMcpToolsPool.put(user, new ConcurrentHashMap<>());
        localMcpClientsPool.put(user, new ConcurrentHashMap<>());
        remoteMcpPool.put(user, new ConcurrentHashMap<>());
        remoteMcpToolsPool.put(user, new ConcurrentHashMap<>());
        remoteMcpClientsPool.put(user, new ConcurrentHashMap<>());
    }

    public void deleteUser(String user) {
        validateUser(user);
        if (localMcpPool.remove(user) == null) {
            throw new IllegalArgumentException("User does not exist: " + user);
        }
        localMcpToolsPool.remove(user);
        closeClients(localMcpClientsPool.remove(user));
        closeRemoteClients(user);
        remoteMcpPool.remove(user);
        remoteMcpToolsPool.remove(user);
        remoteMcpClientsPool.remove(user);
    }

    public boolean containsUser(String user) {
        return user != null && localMcpPool.containsKey(user);
    }

    public void renameUser(String oldUser, String newUser) {
        validateUser(oldUser);
        validateUser(newUser);

        if (oldUser.equals(newUser)) {
            return;
        }
        if (localMcpPool.containsKey(newUser)) {
            throw new IllegalArgumentException("User already exists: " + newUser);
        }

        Map<String, McpInputDto> mcps = localMcpPool.remove(oldUser);
        Map<String, ToolCallback[]> tools = localMcpToolsPool.remove(oldUser);
        Map<String, McpSyncClient> localClients = localMcpClientsPool.remove(oldUser);
        Map<String, RemoteMcpInputDto> remoteMcps = remoteMcpPool.remove(oldUser);
        Map<String, ToolCallback[]> remoteTools = remoteMcpToolsPool.remove(oldUser);
        Map<String, McpSyncClient> remoteClients = remoteMcpClientsPool.remove(oldUser);
        if (mcps == null) {
            createUser(newUser);
            return;
        }

        localMcpPool.put(newUser, mcps);
        localMcpToolsPool.put(newUser, tools == null ? new ConcurrentHashMap<>() : tools);
        localMcpClientsPool.put(newUser, localClients == null ? new ConcurrentHashMap<>() : localClients);
        remoteMcpPool.put(newUser, remoteMcps == null ? new ConcurrentHashMap<>() : remoteMcps);
        remoteMcpToolsPool.put(newUser, remoteTools == null ? new ConcurrentHashMap<>() : remoteTools);
        remoteMcpClientsPool.put(newUser, remoteClients == null ? new ConcurrentHashMap<>() : remoteClients);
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
        profileMcpService.registerDefault(user, mcp);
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

        McpSyncClient previousClient = localMcpClientsPool
                .computeIfAbsent(user, ignored -> new ConcurrentHashMap<>())
                .remove(mcpName);
        if (previousClient != null) {
            previousClient.closeGracefully();
        }

        ServerParameters server = toLocalMcp(mcp);

        StdioClientTransport transport = new StdioClientTransport(
                server,
                new JacksonMcpJsonMapper(new ObjectMapper()));

        McpSyncClient client = createClient(transport, user, mcpName, true);

        client.initialize();

        SyncMcpToolCallbackProvider provider = toolProvider(client, mcpName);

        ToolCallback[] tools = provider.getToolCallbacks();

        profileMcpService.synchronizeTools(
                user,
                mcpName,
                client.listTools().tools().stream()
                        .map(McpSchema.Tool::name)
                        .toList());

        localMcpClientsPool.computeIfAbsent(user, ignored -> new ConcurrentHashMap<>())
                .put(mcpName, client);
        localMcpToolsPool.computeIfAbsent(user, ignored -> new ConcurrentHashMap<>())
                .put(mcpName, tools);
    }

    public void loadPersistedMcp(String user, Mcp persistedMcp) {
        validateUser(user);
        if (persistedMcp == null || persistedMcp.getName() == null) {
            throw new IllegalArgumentException("Persisted MCP cannot be null");
        }
        if (!containsUser(user)) {
            createUser(user);
        }
        if ("local".equalsIgnoreCase(persistedMcp.getType())) {
            McpInputDto input = McpInputDto.builder()
                    .name(persistedMcp.getName())
                    .builder(stringArgument(persistedMcp, "builder"))
                    .args(stringArgument(persistedMcp, "args"))
                    .build();
            localMcpPool.get(user).put(input.getName(), input);
            if (!isLoaded(user, input.getName(), "local")) {
                startLocalMcp(user, input.getName());
            }
            return;
        }

        RemoteMcpInputDto input = RemoteMcpInputDto.builder()
                .name(persistedMcp.getName())
                .url(stringArgument(persistedMcp, "url"))
                .transport(remoteTransport(persistedMcp))
                .headers(stringMapArgument(persistedMcp, "headers"))
                .build();
        remoteMcpPool.get(user).put(input.getName(), input);
        if (!isLoaded(user, input.getName(), "remote")) {
            startRemoteMcp(user, input.getName());
        }
    }

    public void addRemoteMcp(String user, RemoteMcpInputDto mcp) {
        validateUser(user);
        validateRemoteMcp(mcp);
        Map<String, RemoteMcpInputDto> userMcps = remoteMcpPool.get(user);
        if (userMcps == null) {
            throw new IllegalArgumentException("User does not exist: " + user);
        }
        profileMcpService.registerDefaultRemote(user, mcp);
        userMcps.put(mcp.getName(), mcp);
    }

    public void startRemoteMcp(String user, String mcpName) {
        validateUser(user);
        if (mcpName == null || mcpName.isBlank()) {
            throw new IllegalArgumentException("MCP name cannot be null or blank");
        }

        Map<String, RemoteMcpInputDto> userMcps = remoteMcpPool.get(user);
        if (userMcps == null) {
            throw new IllegalArgumentException("User does not exist: " + user);
        }
        RemoteMcpInputDto mcp = userMcps.get(mcpName);
        if (mcp == null) {
            throw new IllegalArgumentException("MCP does not exist: " + mcpName);
        }

        McpSyncClient previousClient = remoteMcpClientsPool
                .computeIfAbsent(user, ignored -> new ConcurrentHashMap<>())
                .remove(mcpName);
        if (previousClient != null) {
            previousClient.closeGracefully();
        }

        McpClientTransport transport = createRemoteTransport(mcp);
        McpSyncClient client = createClient(transport, user, mcpName, false);
        client.initialize();

        ToolCallback[] tools = toolProvider(client, mcpName).getToolCallbacks();
        profileMcpService.synchronizeTools(
                user,
                mcpName,
                client.listTools().tools().stream()
                        .map(McpSchema.Tool::name)
                        .toList());
        remoteMcpClientsPool.computeIfAbsent(user, ignored -> new ConcurrentHashMap<>())
                .put(mcpName, client);
        remoteMcpToolsPool.computeIfAbsent(user, ignored -> new ConcurrentHashMap<>())
                .put(mcpName, tools);
    }

    public void assignRemoteMcpToProfile(String user, String profile, String mcpName) {
        validateUser(user);
        if (mcpName == null || mcpName.isBlank()) {
            throw new IllegalArgumentException("MCP name cannot be null or blank");
        }
        Map<String, RemoteMcpInputDto> userMcps = remoteMcpPool.get(user);
        if (userMcps == null || !userMcps.containsKey(mcpName)) {
            throw new IllegalArgumentException("Remote MCP does not exist: " + mcpName);
        }
        profileMcpService.assignToProfile(user, profile, mcpName);
    }

    public List<ToolCallback> getUserMcpTools(String user) {
        List<ToolCallback> tools = new ArrayList<>();
        addTools(tools, localMcpToolsPool.get(user));
        addTools(tools, remoteMcpToolsPool.get(user));
        return tools;
    }

    public List<ToolCallback> getTools(String user, List<Mcp> mcps) {
        List<ToolCallback> tools = new ArrayList<>();
        for (Mcp mcp : mcps) {
            Map<String, ToolCallback[]> pool = "local".equalsIgnoreCase(mcp.getType())
                    ? localMcpToolsPool.get(user)
                    : remoteMcpToolsPool.get(user);
            if (pool != null) {
                ToolCallback[] callbacks = pool.get(mcp.getName());
                if (callbacks != null) {
                    java.util.Collections.addAll(tools, callbacks);
                }
            }
        }
        return tools;
    }

    public boolean isLoaded(String user, String mcpName, String type) {
        Map<String, McpSyncClient> clients = "local".equalsIgnoreCase(type)
                ? localMcpClientsPool.get(user)
                : remoteMcpClientsPool.get(user);
        return clients != null && clients.containsKey(mcpName);
    }

    public boolean checkHealth(String user, String mcpName, String type) {
        Map<String, McpSyncClient> clients = "local".equalsIgnoreCase(type)
                ? localMcpClientsPool.get(user)
                : remoteMcpClientsPool.get(user);
        McpSyncClient client = clients == null ? null : clients.get(mcpName);
        if (client == null) {
            return false;
        }
        try {
            client.ping();
            return true;
        } catch (Exception exception) {
            return false;
        }
    }

    public void refreshTools(String user, String mcpName, String type) {
        Map<String, McpSyncClient> clients = "local".equalsIgnoreCase(type)
                ? localMcpClientsPool.get(user)
                : remoteMcpClientsPool.get(user);
        McpSyncClient client = clients == null ? null : clients.get(mcpName);
        if (client != null) {
            refreshTools(user, mcpName, type, client.listTools().tools(), client);
        }
    }

    public void restart(String user, String mcpName, String type) {
        if ("local".equalsIgnoreCase(type)) {
            startLocalMcp(user, mcpName);
        } else {
            startRemoteMcp(user, mcpName);
        }
    }

    public void stop(String user, String mcpName, String type) {
        Map<String, McpSyncClient> clients = "local".equalsIgnoreCase(type)
                ? localMcpClientsPool.get(user)
                : remoteMcpClientsPool.get(user);
        Map<String, ToolCallback[]> tools = "local".equalsIgnoreCase(type)
                ? localMcpToolsPool.get(user)
                : remoteMcpToolsPool.get(user);
        McpSyncClient client = clients == null ? null : clients.remove(mcpName);
        if (client != null) {
            client.closeGracefully();
        }
        if (tools != null) {
            tools.remove(mcpName);
        }
        if ("local".equalsIgnoreCase(type)) {
            Map<String, McpInputDto> configs = localMcpPool.get(user);
            if (configs != null) configs.remove(mcpName);
        } else {
            Map<String, RemoteMcpInputDto> configs = remoteMcpPool.get(user);
            if (configs != null) configs.remove(mcpName);
        }
    }

    @PreDestroy
    public void closeAll() {
        localMcpClientsPool.values().forEach(this::closeClients);
        remoteMcpClientsPool.values().forEach(this::closeClients);
        localMcpClientsPool.clear();
        remoteMcpClientsPool.clear();
        localMcpToolsPool.clear();
        remoteMcpToolsPool.clear();
        localMcpPool.clear();
        remoteMcpPool.clear();
    }

    public void assignLocalMcpToProfile(String user, String profile, String mcpName) {
        validateUser(user);
        if (mcpName == null || mcpName.isBlank()) {
            throw new IllegalArgumentException("MCP name cannot be null or blank");
        }
        Map<String, McpInputDto> userMcps = localMcpPool.get(user);
        if (userMcps == null || !userMcps.containsKey(mcpName)) {
            throw new IllegalArgumentException("MCP does not exist: " + mcpName);
        }
        profileMcpService.assignToProfile(user, profile, mcpName);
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

    private void validateRemoteMcp(RemoteMcpInputDto mcp) {
        if (mcp == null) {
            throw new IllegalArgumentException("Remote MCP cannot be null");
        }
        if (mcp.getName() == null || mcp.getName().isBlank()) {
            throw new IllegalArgumentException("Remote MCP name cannot be null or blank");
        }
        if (mcp.getUrl() == null || mcp.getUrl().isBlank()) {
            throw new IllegalArgumentException("Remote MCP URL cannot be null or blank");
        }
        if (mcp.getTransport() == null) {
            mcp.setTransport(RemoteMcpTransport.SSE);
        }
    }

    private McpClientTransport createRemoteTransport(RemoteMcpInputDto mcp) {
        Consumer<HttpRequest.Builder> requestCustomizer = request -> {
            if (mcp.getHeaders() != null) {
                mcp.getHeaders().forEach(request::header);
            }
        };
        return switch (mcp.getTransport()) {
            case SSE -> HttpClientSseClientTransport.builder(mcp.getUrl())
                    .customizeRequest(requestCustomizer)
                    .build();
            case STREAMABLE_HTTP -> HttpClientStreamableHttpTransport.builder(mcp.getUrl())
                    .customizeRequest(requestCustomizer)
                    .build();
        };
    }

    private void closeRemoteClients(String user) {
        Map<String, McpSyncClient> clients = remoteMcpClientsPool.get(user);
        if (clients != null) {
            clients.values().forEach(McpSyncClient::closeGracefully);
        }
    }

    private McpSyncClient createClient(
            McpClientTransport transport,
            String user,
            String mcpName,
            boolean local) {
        AtomicReference<McpSyncClient> reference = new AtomicReference<>();
        McpSyncClient client = McpClient.sync(transport)
                .requestTimeout(Duration.ofSeconds(30))
                .toolsChangeConsumer(tools -> refreshTools(
                        user,
                        mcpName,
                        local ? "local" : "remote",
                        tools,
                        reference.get()))
                .build();
        reference.set(client);
        return client;
    }

    private void refreshTools(
            String user,
            String mcpName,
            String type,
            List<McpSchema.Tool> tools,
            McpSyncClient client) {
        profileMcpService.synchronizeTools(
                user,
                mcpName,
                tools.stream().map(McpSchema.Tool::name).toList());
        if (client == null) {
            return;
        }
        ToolCallback[] callbacks = toolProvider(client, mcpName).getToolCallbacks();
        Map<String, ToolCallback[]> callbackPool = "local".equalsIgnoreCase(type)
                ? localMcpToolsPool.get(user)
                : remoteMcpToolsPool.get(user);
        if (callbackPool != null) {
            callbackPool.put(mcpName, callbacks);
        }
    }

    private SyncMcpToolCallbackProvider toolProvider(
            McpSyncClient client,
            String mcpName) {
        McpToolNamePrefixGenerator prefixGenerator =
                (connectionInfo, tool) -> mcpName + "__" + tool.name();

        return SyncMcpToolCallbackProvider.builder()
                .mcpClients(client)
                .toolNamePrefixGenerator(prefixGenerator)
                .build();
    }

    private void closeClients(Map<String, McpSyncClient> clients) {
        if (clients != null) {
            clients.values().forEach(McpSyncClient::closeGracefully);
        }
    }

    private String stringArgument(Mcp mcp, String key) {
        Object value = mcp.getArguments() == null ? null : mcp.getArguments().get(key);
        return value == null ? "" : String.valueOf(value);
    }

    private RemoteMcpTransport remoteTransport(Mcp mcp) {
        String value = stringArgument(mcp, "transport");
        return value.isBlank() ? RemoteMcpTransport.SSE : RemoteMcpTransport.valueOf(value);
    }

    private Map<String, String> stringMapArgument(Mcp mcp, String key) {
        Object value = mcp.getArguments() == null ? null : mcp.getArguments().get(key);
        if (!(value instanceof Map<?, ?> map)) {
            return new java.util.HashMap<>();
        }
        Map<String, String> result = new java.util.HashMap<>();
        map.forEach((mapKey, mapValue) -> result.put(String.valueOf(mapKey), String.valueOf(mapValue)));
        return result;
    }

    private void addTools(List<ToolCallback> target, Map<String, ToolCallback[]> source) {
        if (source != null) {
            source.values().forEach(callbacks -> {
                if (callbacks != null) {
                    java.util.Collections.addAll(target, callbacks);
                }
            });
        }
    }
}
