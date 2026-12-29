package com.example.harnness.Tools.Mcp;

import com.example.harnness.Models.Llm.Contracts.McpAppDto;
import com.example.harnness.Tools.Mcp.Contracts.McpAppToolCallRequest;
import com.example.harnness.Tools.Mcp.Contracts.McpInputDto;
import com.example.harnness.Tools.Mcp.Contracts.RemoteMcpInputDto;
import com.example.harnness.Tools.Mcp.Contracts.RemoteMcpTransport;
import com.example.harnness.Tools.Mcp.McpStorage.Mcp;
import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.HttpClientSseClientTransport;
import io.modelcontextprotocol.client.transport.ServerParameters;
import io.modelcontextprotocol.client.transport.StdioClientTransport;
import io.modelcontextprotocol.json.jackson3.JacksonMcpJsonMapper;
import io.modelcontextprotocol.spec.McpClientTransport;
import io.modelcontextprotocol.spec.McpSchema;
import jakarta.annotation.PreDestroy;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.mcp.McpToolNamePrefixGenerator;
import org.springframework.ai.mcp.SyncMcpToolCallbackProvider;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.stereotype.Service;

@Service
@Getter
@Setter
@RequiredArgsConstructor
public class McpPool {
    private static final Logger log = LoggerFactory.getLogger(McpPool.class);
    // User & Registered Mcp
    private final Map<String, Map<String, McpInputDto>> localMcpPool = new ConcurrentHashMap<>();
    private final Map<String, Map<String, ToolCallback[]>> localMcpToolsPool = new ConcurrentHashMap<>();
    private final Map<String, Map<String, McpSyncClient>> localMcpClientsPool = new ConcurrentHashMap<>();
    private final Map<String, Map<String, RemoteMcpInputDto>> remoteMcpPool = new ConcurrentHashMap<>();
    private final Map<String, Map<String, ToolCallback[]>> remoteMcpToolsPool = new ConcurrentHashMap<>();
    private final Map<String, Map<String, McpSyncClient>> remoteMcpClientsPool = new ConcurrentHashMap<>();
    private final com.example.harnness.Tools.Mcp.McpStorage.McpService profileMcpService;

    /** Creates the in-memory MCP registries for an application user. */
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

    /** Stops the user's MCP clients and removes all in-memory MCP state. */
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

    /** Returns whether the pool has initialized state for the user. */
    public boolean containsUser(String user) {
        return user != null && localMcpPool.containsKey(user);
    }

    /** Moves all MCP state from an old user key to a new user key. */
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

    /** Converts a local MCP DTO into the process parameters used by the MCP client. */
    public ServerParameters toLocalMcp(McpInputDto dto) {
        validateMcp(dto);
        return ServerParameters.builder(dto.getBuilder())
                .args(splitArgs(dto.getArgs()))
                .env(dto.getEnv())
                .build();
    }

    /** Registers a local MCP configuration for a user. */
    public void addLocalMcp(String user, McpInputDto mcp) {
        validateUser(user);
        validateMcp(mcp);
        Map<String, McpInputDto> userMcps = localMcpPool.get(user);
        if (userMcps == null) {
            throw new IllegalArgumentException("User does not exist: " + user);
        }
        profileMcpService.registerDefault(user, mcp);
        userMcps.put(mcp.getName(), mcp);
    }

    /** Registers multiple local MCP configurations for a user. */
    public void addAllLocalMcp(String user, List<McpInputDto> mcpList) {
        if (mcpList == null) {
            throw new IllegalArgumentException("MCP list cannot be null");
        }
        for (McpInputDto mcpInputDto : mcpList) {
            addLocalMcp(user, mcpInputDto);
        }
    }

    /** Starts a registered local MCP and caches its client and tools. */
    public void startLocalMcp(String user, String mcpName) {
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
                new JacksonMcpJsonMapper(
                        tools.jackson.databind.json.JsonMapper.builder().build()));

        McpSyncClient client = createClient(transport, user, mcpName, true);

        client.initialize();

        SyncMcpToolCallbackProvider provider = toolProvider(client, mcpName);

        ToolCallback[] tools = provider.getToolCallbacks();

        profileMcpService.synchronizeTools(
                user,
                mcpName,
                client.listTools().tools().stream().map(McpSchema.Tool::name).toList());

        localMcpClientsPool
                .computeIfAbsent(user, ignored -> new ConcurrentHashMap<>())
                .put(mcpName, client);
        localMcpToolsPool
                .computeIfAbsent(user, ignored -> new ConcurrentHashMap<>())
                .put(mcpName, tools);
    }

    /** Loads a persisted MCP into the runtime pool and starts it when needed. */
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
                    .env(stringMapArgument(persistedMcp, "env"))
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

    /** Registers a remote MCP configuration for a user. */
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

    /** Starts a registered remote MCP and caches its client and tools. */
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

        McpSyncClient client;
        if (mcp.getTransport() == RemoteMcpTransport.AUTO) {
            // Most modern endpoints use Streamable HTTP; explicit SSE paths are legacy endpoints.
            RemoteMcpTransport detectedTransport = mcp.getUrl().toLowerCase().matches(".*\\/(sse|events)\\/?$")
                    ? RemoteMcpTransport.SSE
                    : RemoteMcpTransport.STREAMABLE_HTTP;
            client = createRemoteClient(user, mcpName, mcp, detectedTransport);
        } else {
            client = createRemoteClient(user, mcpName, mcp, mcp.getTransport());
        }

        ToolCallback[] tools = toolProvider(client, mcpName).getToolCallbacks();
        profileMcpService.synchronizeTools(
                user,
                mcpName,
                client.listTools().tools().stream().map(McpSchema.Tool::name).toList());
        remoteMcpClientsPool
                .computeIfAbsent(user, ignored -> new ConcurrentHashMap<>())
                .put(mcpName, client);
        remoteMcpToolsPool
                .computeIfAbsent(user, ignored -> new ConcurrentHashMap<>())
                .put(mcpName, tools);
    }

    /** Connects to a remote MCP temporarily and returns its advertised tool names. */
    public List<String> validateRemoteMcp(String user, RemoteMcpInputDto mcp) {
        validateUser(user);
        validateRemoteMcp(mcp);
        RemoteMcpTransport transport = mcp.getTransport() == RemoteMcpTransport.AUTO
                ? detectRemoteTransport(mcp.getUrl())
                : mcp.getTransport();
        McpSyncClient client = createRemoteClient(user, mcp.getName(), mcp, transport);
        try {
            return client.listTools().tools().stream().map(McpSchema.Tool::name).toList();
        } finally {
            client.closeGracefully();
        }
    }

    /** Launches a local MCP temporarily and returns its advertised tool names. */
    public List<String> validateLocalMcp(String user, McpInputDto mcp) {
        validateUser(user);
        validateMcp(mcp);
        McpSyncClient client = McpClient.sync(new StdioClientTransport(
                        toLocalMcp(mcp),
                        new JacksonMcpJsonMapper(
                                tools.jackson.databind.json.JsonMapper.builder().build())))
                .build();
        try {
            client.initialize();
            return client.listTools().tools().stream().map(McpSchema.Tool::name).toList();
        } finally {
            client.closeGracefully();
        }
    }

    /** Assigns a registered remote MCP to a profile in persistent storage. */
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

    /** Returns all cached MCP tools belonging to a user. */
    public List<ToolCallback> getUserMcpTools(String user) {
        List<ToolCallback> tools = new ArrayList<>();
        addTools(tools, localMcpToolsPool.get(user));
        addTools(tools, remoteMcpToolsPool.get(user));
        return tools;
    }

    /** Returns cached tools for the selected persisted MCP configurations. */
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

    /** Reads the UI resource advertised by a qualified MCP tool, when present. */
    public Optional<McpAppDto> readAppForTool(String user, String qualifiedToolName) {
        McpToolNameParser.Parts parts;
        try {
            parts = McpToolNameParser.split(qualifiedToolName);
        } catch (IllegalArgumentException exception) {
            return Optional.empty();
        }

        McpSyncClient client = clientFor(user, parts.mcpName());
        if (client == null) return Optional.empty();

        McpSchema.Tool tool = client.listTools().tools().stream()
                .filter(candidate -> parts.toolName().equals(candidate.name()))
                .findFirst()
                .orElse(null);
        if (tool == null) {
            log.info("MCP App tool metadata not found for {}", qualifiedToolName);
            return Optional.empty();
        }

        String resourceUri = appResourceUri(tool.meta());
        if (resourceUri == null) {
            log.info("MCP tool {} has no UI resource metadata: {}", qualifiedToolName, tool.meta());
            return Optional.empty();
        }

        log.info("Reading MCP App resource {} for tool {}", resourceUri, qualifiedToolName);
        McpSchema.ReadResourceResult result = client.readResource(new McpSchema.ReadResourceRequest(resourceUri));
        if (result == null || result.contents() == null || result.contents().isEmpty()) {
            log.warn("MCP App resource {} returned no content", resourceUri);
            return Optional.empty();
        }
        McpSchema.ResourceContents content = result.contents().get(0);
        String resourceText;
        String mimeType = content.mimeType();
        if (content instanceof McpSchema.TextResourceContents text) {
            resourceText = text.text();
        } else if (content instanceof McpSchema.BlobResourceContents blob) {
            resourceText = new String(
                    java.util.Base64.getDecoder().decode(blob.blob()), java.nio.charset.StandardCharsets.UTF_8);
        } else {
            log.warn(
                    "MCP App resource {} was not readable content: {}",
                    resourceUri,
                    content.getClass().getName());
            return Optional.empty();
        }
        log.info(
                "MCP App resource {} loaded (mimeType={}, chars={})",
                resourceUri,
                mimeType,
                resourceText == null ? 0 : resourceText.length());
        return Optional.of(
                new McpAppDto(null, null, null, null, resourceUri, mimeType, resourceText, null, null, Map.of()));
    }

    /** Calls a tool requested by an embedded MCP App through its owning client. */
    public McpSchema.CallToolResult callAppTool(McpAppToolCallRequest request) {
        if (request == null || isBlank(request.user()) || isBlank(request.mcpName()) || isBlank(request.toolName())) {
            throw new IllegalArgumentException("user, mcpName, and toolName are required");
        }
        McpSyncClient client = clientFor(request.user(), request.mcpName());
        if (client == null) {
            throw new IllegalArgumentException("MCP is not loaded: " + request.mcpName());
        }
        boolean knownTool = client.listTools().tools().stream()
                .anyMatch(tool -> request.toolName().equals(tool.name()));
        if (!knownTool) {
            throw new IllegalArgumentException("Tool does not belong to MCP: " + request.toolName());
        }
        return client.callTool(new McpSchema.CallToolRequest(
                request.toolName(), request.arguments() == null ? Map.of() : request.arguments()));
    }

    /** Lists tools exposed by the MCP connection that owns an App. */
    public List<McpSchema.Tool> listAppTools(String user, String mcpName) {
        McpSyncClient client = clientFor(user, mcpName);
        if (client == null) {
            throw new IllegalArgumentException("MCP is not loaded: " + mcpName);
        }
        return client.listTools().tools();
    }

    private McpSyncClient clientFor(String user, String mcpName) {
        McpSyncClient client = findClient(localMcpClientsPool.get(user), mcpName);
        if (client != null) return client;
        return findClient(remoteMcpClientsPool.get(user), mcpName);
    }

    private McpSyncClient findClient(Map<String, McpSyncClient> clients, String providerName) {
        if (clients == null) return null;
        return clients.entrySet().stream()
                .filter(entry -> entry.getKey().equals(providerName)
                        || McpToolNameParser.providerSafe(entry.getKey()).equals(providerName))
                .map(Map.Entry::getValue)
                .findFirst()
                .orElse(null);
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private String appResourceUri(Map<String, Object> metadata) {
        if (metadata == null) return null;
        Object direct = metadata.get("ui/resourceUri");
        if (direct instanceof String uri && !uri.isBlank()) return uri;
        Object ui = metadata.get("ui");
        if (ui instanceof Map<?, ?> uiMap) {
            Object nested = uiMap.get("resourceUri");
            if (nested instanceof String uri && !uri.isBlank()) return uri;
        }
        return null;
    }

    /** Returns whether the requested MCP currently has an active client. */
    public boolean isLoaded(String user, String mcpName, String type) {
        Map<String, McpSyncClient> clients =
                "local".equalsIgnoreCase(type) ? localMcpClientsPool.get(user) : remoteMcpClientsPool.get(user);
        return clients != null && clients.containsKey(mcpName);
    }

    /** Pings an active MCP client and reports whether it is healthy. */
    public boolean checkHealth(String user, String mcpName, String type) {
        Map<String, McpSyncClient> clients =
                "local".equalsIgnoreCase(type) ? localMcpClientsPool.get(user) : remoteMcpClientsPool.get(user);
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

    /** Refreshes the tools cached for an active MCP client. */
    public void refreshTools(String user, String mcpName, String type) {
        Map<String, McpSyncClient> clients =
                "local".equalsIgnoreCase(type) ? localMcpClientsPool.get(user) : remoteMcpClientsPool.get(user);
        McpSyncClient client = clients == null ? null : clients.get(mcpName);
        if (client != null) {
            refreshTools(user, mcpName, type, client.listTools().tools(), client);
        }
    }

    /** Restarts a local or remote MCP using its registered transport type. */
    public void restart(String user, String mcpName, String type) {
        if ("local".equalsIgnoreCase(type)) {
            startLocalMcp(user, mcpName);
        } else {
            startRemoteMcp(user, mcpName);
        }
    }

    /** Stops an MCP client and removes its cached configuration and tools. */
    public void stop(String user, String mcpName, String type) {
        Map<String, McpSyncClient> clients =
                "local".equalsIgnoreCase(type) ? localMcpClientsPool.get(user) : remoteMcpClientsPool.get(user);
        Map<String, ToolCallback[]> tools =
                "local".equalsIgnoreCase(type) ? localMcpToolsPool.get(user) : remoteMcpToolsPool.get(user);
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

    /** Closes all MCP clients when the application shuts down. */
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

    /** Assigns a registered local MCP to a profile in persistent storage. */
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

    /** Validates the required fields for a local MCP configuration. */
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

    /** Validates the required fields for a remote MCP configuration. */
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

    /** Creates and initializes a remote MCP client, closing it if initialization fails. */
    private McpSyncClient createRemoteClient(
            String user, String mcpName, RemoteMcpInputDto mcp, RemoteMcpTransport transportType) {
        McpSyncClient client = null;
        try {
            client = createClient(createRemoteTransport(mcp, transportType), user, mcpName, false);
            client.initialize();
            return client;
        } catch (RuntimeException exception) {
            if (client != null) {
                client.closeGracefully();
            }
            throw exception;
        }
    }

    /** Builds the transport implementation for the selected remote protocol. */
    private McpClientTransport createRemoteTransport(RemoteMcpInputDto mcp, RemoteMcpTransport transportType) {
        HttpClient.Builder clientBuilder = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .followRedirects(HttpClient.Redirect.NORMAL);
        Consumer<HttpRequest.Builder> requestCustomizer = request -> {
            if (mcp.getHeaders() != null) {
                mcp.getHeaders().forEach(request::header);
            }
        };
        return switch (transportType) {
            case SSE -> HttpClientSseClientTransport.builder(mcp.getUrl())
                    .clientBuilder(clientBuilder)
                    .httpRequestCustomizer((request, method, uri, body, context) -> requestCustomizer.accept(request))
                    .build();
            case STREAMABLE_HTTP -> new CompatibleStreamableHttpTransport(mcp.getUrl(), mcp.getHeaders());
            case AUTO -> throw new IllegalArgumentException(
                    "AUTO transport must be resolved before creating a transport");
        };
    }

    /** Infers a remote transport from conventional SSE endpoint suffixes. */
    private RemoteMcpTransport detectRemoteTransport(String url) {
        return url.toLowerCase().matches(".*\\/(sse|events)\\/?$")
                ? RemoteMcpTransport.SSE
                : RemoteMcpTransport.STREAMABLE_HTTP;
    }

    /** Closes all remote clients registered for one user. */
    private void closeRemoteClients(String user) {
        Map<String, McpSyncClient> clients = remoteMcpClientsPool.get(user);
        if (clients != null) {
            clients.values().forEach(McpSyncClient::closeGracefully);
        }
    }

    /** Creates a configured MCP client with a tool-change callback. */
    private McpSyncClient createClient(McpClientTransport transport, String user, String mcpName, boolean local) {
        AtomicReference<McpSyncClient> reference = new AtomicReference<>();
        McpSyncClient client = McpClient.sync(transport)
                .requestTimeout(Duration.ofSeconds(30))
                .capabilities(McpSchema.ClientCapabilities.builder()
                        .extensions(Map.of("io.modelcontextprotocol/ui", Map.of()))
                        .build())
                .toolsChangeConsumer(
                        tools -> refreshTools(user, mcpName, local ? "local" : "remote", tools, reference.get()))
                .build();
        reference.set(client);
        return client;
    }

    /** Updates persistent tool metadata and the in-memory callback cache. */
    private void refreshTools(
            String user, String mcpName, String type, List<McpSchema.Tool> tools, McpSyncClient client) {
        profileMcpService.synchronizeTools(
                user, mcpName, tools.stream().map(McpSchema.Tool::name).toList());
        if (client == null) {
            return;
        }
        ToolCallback[] callbacks = toolProvider(client, mcpName).getToolCallbacks();
        Map<String, ToolCallback[]> callbackPool =
                "local".equalsIgnoreCase(type) ? localMcpToolsPool.get(user) : remoteMcpToolsPool.get(user);
        if (callbackPool != null) {
            callbackPool.put(mcpName, callbacks);
        }
    }

    /** Creates the Spring AI tool provider with MCP-prefixed tool names. */
    private SyncMcpToolCallbackProvider toolProvider(McpSyncClient client, String mcpName) {
        McpToolNamePrefixGenerator prefixGenerator = (connectionInfo, tool) ->
                McpToolNameParser.providerSafe(mcpName) + "__" + McpToolNameParser.providerSafe(tool.name());

        return SyncMcpToolCallbackProvider.builder()
                .mcpClients(client)
                .toolNamePrefixGenerator(prefixGenerator)
                .build();
    }

    /** Closes every client in a client registry. */
    private void closeClients(Map<String, McpSyncClient> clients) {
        if (clients != null) {
            clients.values().forEach(McpSyncClient::closeGracefully);
        }
    }

    /** Reads an MCP argument as a string, returning an empty value when absent. */
    private String stringArgument(Mcp mcp, String key) {
        Object value = mcp.getArguments() == null ? null : mcp.getArguments().get(key);
        return value == null ? "" : String.valueOf(value);
    }

    /** Reads the persisted remote transport or falls back to SSE. */
    private RemoteMcpTransport remoteTransport(Mcp mcp) {
        String value = stringArgument(mcp, "transport");
        return value.isBlank() ? RemoteMcpTransport.SSE : RemoteMcpTransport.valueOf(value);
    }

    /** Converts a persisted JSON map argument into string HTTP headers. */
    private Map<String, String> stringMapArgument(Mcp mcp, String key) {
        Object value = mcp.getArguments() == null ? null : mcp.getArguments().get(key);
        if (!(value instanceof Map<?, ?> map)) {
            return new java.util.HashMap<>();
        }
        Map<String, String> result = new java.util.HashMap<>();
        map.forEach((mapKey, mapValue) -> result.put(String.valueOf(mapKey), String.valueOf(mapValue)));
        return result;
    }

    /** Appends all callbacks in a tool registry to the target list. */
    private void addTools(List<ToolCallback> target, Map<String, ToolCallback[]> source) {
        if (source != null) {
            source.values().forEach(callbacks -> {
                if (callbacks != null) {
                    java.util.Collections.addAll(target, callbacks);
                }
            });
        }
    }

    /** Splits a local MCP argument string into process arguments. */
    private List<String> splitArgs(String args) {
        return Arrays.stream(args.trim().split("\\s+"))
                .filter(argument -> !argument.isBlank())
                .toList();
    }

    /** Validates that a user identifier is present. */
    private void validateUser(String user) {
        if (user == null || user.isBlank()) {
            throw new IllegalArgumentException("User cannot be null or blank");
        }
    }
}
