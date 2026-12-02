package com.example.harnness.Tools.Mcp;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.harnness.Tools.Mcp.Contracts.McpInputDto;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/mcp")
@RequiredArgsConstructor
public class McpController {

    private final McpService mcpService;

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

    @PostMapping("/users/{user}/servers/{mcpName}/start")
    public ResponseEntity<Void> startLocalMcp(
            @PathVariable String user,
            @PathVariable String mcpName) {
        mcpService.startLocalMcp(user, mcpName);
        return ResponseEntity.ok().build();
    }
}
