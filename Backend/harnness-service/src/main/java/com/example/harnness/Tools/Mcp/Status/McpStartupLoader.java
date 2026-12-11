package com.example.harnness.Tools.Mcp.Status;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;

import com.example.harnness.Tools.Mcp.Status.McpRuntimeService;

@Component
@RequiredArgsConstructor
public class McpStartupLoader implements ApplicationRunner {

    private final McpRuntimeService mcpRuntimeService;

    @Override
    public void run(ApplicationArguments args) {
        mcpRuntimeService.startEagerMcps();
    }
}
