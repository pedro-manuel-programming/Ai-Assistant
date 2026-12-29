package com.example.harnness.Controller.Mcp;

import com.example.harnness.ProfileSettings.Chat.Response.Response;
import com.example.harnness.ProfileSettings.Chat.Response.ResponseRepo;
import com.example.harnness.Tools.Mcp.Contracts.McpAppToolCallRequest;
import com.example.harnness.Tools.Mcp.McpPool;
import io.modelcontextprotocol.spec.McpSchema;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.ObjectMapper;

@RestController
@RequestMapping("/mcp-apps")
@RequiredArgsConstructor
public class McpAppController {
    private final McpPool mcpPool;
    private final ResponseRepo responseRepo;
    private final ObjectMapper objectMapper;

    @PostMapping("/tools/call")
    public McpSchema.CallToolResult callTool(
            @RequestBody McpAppToolCallRequest request, Authentication authentication) {
        requireUser(request.user(), authentication);
        return mcpPool.callAppTool(request);
    }

    @GetMapping("/tools/list")
    public List<McpSchema.Tool> listTools(
            @RequestParam String user, @RequestParam String mcpName, Authentication authentication) {
        requireUser(user, authentication);
        return mcpPool.listAppTools(user, mcpName);
    }

    @GetMapping(value = "/resource", produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> resource(
            @RequestParam String user,
            @RequestParam String mcpName,
            @RequestParam String toolName,
            Authentication authentication) {
        requireUser(user, authentication);
        String qualifiedName = mcpName + "__" + toolName;
        return mcpPool.readAppForTool(user, qualifiedName)
                .map(app -> ResponseEntity.ok()
                        .header(
                                "Content-Security-Policy",
                                "default-src 'self' data: blob:; "
                                        + "script-src 'self' 'unsafe-inline' 'unsafe-eval' https:; "
                                        + "style-src 'self' 'unsafe-inline' https:; "
                                        + "img-src 'self' data: blob: https:; "
                                        + "media-src 'self' data: blob: https:; "
                                        + "worker-src 'self' blob: https:; "
                                        + "connect-src 'self' https: wss:; "
                                        + "frame-src 'none'; object-src 'none';")
                        .body(app.content()))
                .orElseGet(() -> ResponseEntity.<String>notFound().build());
    }

    @GetMapping(value = "/stored-resource/{responseId}", produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> storedResource(
            @org.springframework.web.bind.annotation.PathVariable Long responseId) {
        Response response = responseRepo.findById(responseId).orElse(null);
        if (response == null || response.getMcpAppMetadata() == null) {
            return ResponseEntity.notFound().build();
        }
        try {
            com.example.harnness.Models.Llm.Contracts.McpAppDto app = objectMapper.readValue(
                    response.getMcpAppMetadata(), com.example.harnness.Models.Llm.Contracts.McpAppDto.class);
            return ResponseEntity.ok()
                    .header("Content-Security-Policy", contentSecurityPolicy())
                    .body(app.content());
        } catch (Exception exception) {
            return ResponseEntity.notFound().build();
        }
    }

    private String contentSecurityPolicy() {
        return "default-src 'self' data: blob:; "
                + "script-src 'self' 'unsafe-inline' 'unsafe-eval' https:; "
                + "style-src 'self' 'unsafe-inline' https:; "
                + "img-src 'self' data: blob: https:; "
                + "media-src 'self' data: blob: https:; "
                + "worker-src 'self' blob: https:; "
                + "connect-src 'self' https: wss:; "
                + "frame-src 'none'; object-src 'none';";
    }

    private void requireUser(String requestedUser, Authentication authentication) {
        String email = authentication.getPrincipal() instanceof Jwt jwt ? jwt.getClaimAsString("email") : null;
        if (!requestedUser.equalsIgnoreCase(email)) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.FORBIDDEN,
                    "User resource does not belong to the authenticated user");
        }
    }
}
