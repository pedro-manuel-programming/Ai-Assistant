package com.example.harnness.Tools.Mcp.Status;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class McpStartupLoader implements ApplicationRunner {

    private final McpRuntimeService mcpRuntimeService;

    @Override
    public void run(ApplicationArguments args) {
        mcpRuntimeService.startEagerMcps();
    }
}
