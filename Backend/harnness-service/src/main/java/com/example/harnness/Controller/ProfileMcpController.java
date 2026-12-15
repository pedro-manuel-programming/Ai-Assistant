package com.example.harnness.Controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import com.example.harnness.Tools.Mcp.Status.McpRuntimeService;
import com.example.harnness.Tools.Mcp.McpPool;
import com.example.harnness.Tools.Mcp.Contracts.RemoteMcpInputDto;
import com.example.harnness.Tools.Mcp.Contracts.RemoteMcpTransport;
import com.example.harnness.Tools.Mcp.McpStorage.Mcp;
import com.example.harnness.Tools.Mcp.McpStorage.McpService;
import com.example.harnness.Tools.Mcp.McpStorage.Tools.McpTool;
import com.example.harnness.Tools.Mcp.McpStorage.Tools.McpToolService;
import com.example.harnness.Tools.Mcp.Contracts.McpInputDto;
import java.util.Map;

@RestController("profileMcpController")
@RequestMapping("/users/{userId}/profile-settings/{profileSettingsId}/mcps")
@RequiredArgsConstructor
@Validated
public class ProfileMcpController {

    private final McpService mcpService;
    private final McpRuntimeService mcpRuntimeService;
    private final McpPool mcpPool;
    private final McpToolService mcpToolService;

    @PostMapping
    public ResponseEntity<Mcp> create(
            @PathVariable Long userId,
            @PathVariable Long profileSettingsId,
            @Valid @RequestBody Mcp mcp) {
        return ResponseEntity.status(HttpStatus.CREATED).body(mcpService.create(userId, profileSettingsId, mcp));
    }

    @GetMapping
    public List<Mcp> findAll(@PathVariable Long userId, @PathVariable Long profileSettingsId) {
        return mcpService.findAll(userId, profileSettingsId);
    }

    @PostMapping("/validate")
    public List<String> validate(
            @PathVariable Long userId,
            @PathVariable Long profileSettingsId,
            @RequestBody Mcp mcp) {
        try {
            // Read the user-provided MCP configuration and use an empty map when no arguments were supplied.
            Map<String, Object> arguments = mcp.getArguments() == null ? Map.of() : mcp.getArguments();

            if ("local".equalsIgnoreCase(mcp.getType())) {
                // Convert the persisted MCP shape into the DTO required to launch a local process.
                McpInputDto input = McpInputDto.builder()
                        .name(mcp.getName())
                        .builder(String.valueOf(arguments.get("builder")))
                        .args(String.valueOf(arguments.get("args")))
                        .build();

                // Start a temporary validation client and return the tools exposed by the local MCP.
                return mcpPool.validateLocalMcp("validation-" + userId, input);
            }

            if (!"remote".equalsIgnoreCase(mcp.getType())) {
                // Reject configurations that cannot be interpreted as local or remote MCPs.
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported MCP type: " + mcp.getType());
            }

            // Convert remote URL, transport, and authentication headers into the runtime DTO.
            RemoteMcpInputDto input = RemoteMcpInputDto.builder()
                    .name(mcp.getName())
                    .url(String.valueOf(arguments.get("url")))
                    .transport(parseTransport(arguments.get("transport")))
                    .headers(stringHeaders(arguments.get("headers")))
                    .build();

            // Connect to the remote MCP temporarily and return its available tools.
            return mcpPool.validateRemoteMcp("validation-" + userId, input);
        } catch (ResponseStatusException exception) {
            // Preserve intentional client errors such as unsupported types or transports.
            throw exception;
        } catch (RuntimeException exception) {
            // Convert connection and startup failures into a gateway error with the root cause included.
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "MCP validation failed: " + rootMessage(exception),
                    exception);
        }
    }

    @GetMapping("/{id}")
    public Mcp findById(
            @PathVariable Long userId,
            @PathVariable Long profileSettingsId,
            @PathVariable Long id) {
        return mcpService.findById(userId, profileSettingsId, id);
    }

    @GetMapping("/{id}/tools")
    public List<McpTool> findTools(
            @PathVariable Long userId,
            @PathVariable Long profileSettingsId,
            @PathVariable Long id) {
        try {
            mcpRuntimeService.ensureStarted(userId, profileSettingsId, id);
        } catch (RuntimeException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Unable to discover tools from MCP " + id + ": " + rootMessage(exception),
                    exception);
        }
        return mcpService.findTools(userId, profileSettingsId, id);
    }


    @PostMapping("/{id}/assign")
    public ResponseEntity<Void> assign(
            @PathVariable Long userId,
            @PathVariable Long profileSettingsId,
            @PathVariable Long id) {
        mcpService.assignToProfile(userId, profileSettingsId, id);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{id}/tools/{toolId}")
    public McpTool updateTool(
            @PathVariable Long userId,
            @PathVariable Long profileSettingsId,
            @PathVariable Long id,
            @PathVariable Long toolId,
            @Valid @RequestBody McpTool tool) {
        mcpService.findById(userId, profileSettingsId, id);
        return mcpToolService.update(id, toolId, tool);
    }

    @PutMapping("/{id}")
    public Mcp update(
            @PathVariable Long userId,
            @PathVariable Long profileSettingsId,
            @PathVariable Long id,
            @Valid @RequestBody Mcp mcp) {
        return mcpService.update(userId, profileSettingsId, id, mcp);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @PathVariable Long userId,
            @PathVariable Long profileSettingsId,
            @PathVariable Long id) {
        mcpService.delete(userId, profileSettingsId, id);
        return ResponseEntity.noContent().build();
    }

    private String rootMessage(Throwable exception) {
        Throwable root = exception;
        while (root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }
        return root.getMessage() == null ? root.getClass().getSimpleName() : root.getMessage();
    }

    private RemoteMcpTransport parseTransport(Object value) {
        try {
            // AUTO lets the runtime choose between SSE and Streamable HTTP.
            return value == null ? RemoteMcpTransport.AUTO : RemoteMcpTransport.valueOf(String.valueOf(value));
        } catch (IllegalArgumentException exception) {
            // Transport values are part of the client request, so invalid values are a bad request.
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported MCP transport: " + value);
        }
    }

    private Map<String, String> stringHeaders(Object value) {
        if (!(value instanceof Map<?, ?> headers)) {
            // Missing or malformed headers mean that no custom headers should be sent.
            return Map.of();
        }

        // Normalize arbitrary JSON keys and values into HTTP header strings.
        return headers.entrySet().stream().collect(java.util.stream.Collectors.toMap(
                entry -> String.valueOf(entry.getKey()), entry -> String.valueOf(entry.getValue())));
    }
}
