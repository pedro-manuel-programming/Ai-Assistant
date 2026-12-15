package com.example.harnness.Controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.example.harnness.Tools.Mcp.McpService;
import com.example.harnness.Tools.Mcp.Status.McpRuntimeService;
import com.example.harnness.Tools.Mcp.Status.McpStatusDto;

import lombok.RequiredArgsConstructor;

@RestController("runtimeMcpController")
@RequestMapping("/mcp")
@RequiredArgsConstructor
public class RuntimeMcpController {

    private final McpService mcpService;
    private final McpRuntimeService mcpRuntimeService;

    @PostMapping("/users/{user}/mcps/{mcpName}/start")
    public ResponseEntity<Void> startMcp(
            @PathVariable String user,
            @PathVariable String mcpName) {
        mcpRuntimeService.start(user, mcpName);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/users/{user}/mcps/{mcpName}/stop")
    public ResponseEntity<Void> stopMcp(
            @PathVariable String user,
            @PathVariable String mcpName) {
        mcpRuntimeService.stop(user, mcpName);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/users/{user}/mcps/{mcpName}/restart")
    public ResponseEntity<Void> restartMcp(
            @PathVariable String user,
            @PathVariable String mcpName) {
        mcpRuntimeService.restart(user, mcpName);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/users/{user}/mcps/{mcpName}/reload")
    public ResponseEntity<Void> reloadMcp(
            @PathVariable String user,
            @PathVariable String mcpName) {
        mcpRuntimeService.reload(user, mcpName);
        return ResponseEntity.ok().build();
    }

    @PutMapping("/users/{user}/mcps/{mcpName}/enabled")
    public ResponseEntity<Void> setMcpEnabled(
            @PathVariable String user,
            @PathVariable String mcpName,
            @RequestParam boolean enabled) {
        mcpRuntimeService.setEnabled(user, mcpName, enabled);
        return ResponseEntity.ok().build();
    }

    @PutMapping("/users/{user}/mcps/{mcpName}/load-policy")
    public ResponseEntity<Void> setMcpLoadPolicy(
            @PathVariable String user,
            @PathVariable String mcpName,
            @RequestParam com.example.harnness.Tools.Mcp.McpStorage.enums.McpLoadPolicy policy) {
        mcpRuntimeService.setLoadPolicy(user, mcpName, policy);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/users/{user}/mcps/status")
    public List<McpStatusDto> getMcpStatuses(@PathVariable String user) {
        return mcpRuntimeService.getStatuses(user);
    }
}
