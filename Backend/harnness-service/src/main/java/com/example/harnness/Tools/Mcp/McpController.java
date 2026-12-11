package com.example.harnness.Tools.Mcp;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.example.harnness.Tools.Mcp.Contracts.McpInputDto;
import com.example.harnness.Tools.Mcp.Contracts.RemoteMcpInputDto;
import com.example.harnness.Tools.Mcp.Status.McpRuntimeService;
import com.example.harnness.Tools.Mcp.Status.McpStatusDto;

import lombok.RequiredArgsConstructor;

@RestController("runtimeMcpController")
@RequestMapping("/mcp")
@RequiredArgsConstructor
public class McpController {

    private final McpService mcpService;
    private final McpRuntimeService mcpRuntimeService;

    @PostMapping("/users/{user}")
    public ResponseEntity<Void> createUser(@PathVariable String user) {
        mcpService.createUser(user);
        return ResponseEntity.status(201).build();
    }

    @DeleteMapping("/users/{user}")
    public ResponseEntity<Void> deleteUser(@PathVariable String user) {
        mcpService.deleteUser(user);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/users/{user}/servers")
    public ResponseEntity<Void> addLocalMcp(
            @PathVariable String user,
            @RequestBody McpInputDto input) {
        mcpService.addLocalMcp(user, input);
        return ResponseEntity.status(201).build();
    }

    @PostMapping("/users/{user}/servers/bulk")
    public ResponseEntity<Void> addAllLocalMcp(
            @PathVariable String user,
            @RequestBody List<McpInputDto> inputs) {
        mcpService.addAllLocalMcp(user, inputs);
        return ResponseEntity.status(201).build();
    }

    @PostMapping("/users/{user}/remote-servers")
    public ResponseEntity<Void> addRemoteMcp(
            @PathVariable String user,
            @RequestBody RemoteMcpInputDto input) {
        mcpService.addRemoteMcp(user, input);
        return ResponseEntity.status(201).build();
    }

    @PostMapping("/users/{user}/servers/{mcpName}/start")
    public ResponseEntity<Void> startLocalMcp(
            @PathVariable String user,
            @PathVariable String mcpName) {
        mcpService.startLocalMcp(user, mcpName);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/users/{user}/remote-servers/{mcpName}/start")
    public ResponseEntity<Void> startRemoteMcp(
            @PathVariable String user,
            @PathVariable String mcpName) {
        mcpService.startRemoteMcp(user, mcpName);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/users/{user}/profiles/{profile}/remote-servers/{mcpName}")
    public ResponseEntity<Void> assignRemoteMcpToProfile(
            @PathVariable String user,
            @PathVariable String profile,
            @PathVariable String mcpName) {
        mcpService.assignRemoteMcpToProfile(user, profile, mcpName);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/users/{user}/profiles/{profile}/servers/{mcpName}")
    public ResponseEntity<Void> assignLocalMcpToProfile(
            @PathVariable String user,
            @PathVariable String profile,
            @PathVariable String mcpName) {
        mcpService.assignLocalMcpToProfile(user, profile, mcpName);
        return ResponseEntity.ok().build();
    }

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
            @RequestParam com.example.harnness.ProfileSettings.Mcp.enums.McpLoadPolicy policy) {
        mcpRuntimeService.setLoadPolicy(user, mcpName, policy);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/users/{user}/mcps/status")
    public List<McpStatusDto> getMcpStatuses(@PathVariable String user) {
        return mcpRuntimeService.getStatuses(user);
    }
}
