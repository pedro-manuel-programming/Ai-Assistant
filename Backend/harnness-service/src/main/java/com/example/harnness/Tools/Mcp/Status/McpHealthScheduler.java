package com.example.harnness.Tools.Mcp.Status;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;

import com.example.harnness.Tools.Mcp.Status.McpRuntimeService;

@Component
@RequiredArgsConstructor
public class McpHealthScheduler {

    private final McpRuntimeService mcpRuntimeService;

    @Scheduled(fixedDelayString = "${mcp.health-check.delay:30000}")
    public void checkMcpHealth() {
        mcpRuntimeService.checkActiveMcps();
        mcpRuntimeService.retryFailedMcps();
    }

    @Scheduled(fixedDelayString = "${mcp.tools-check.delay:12h}")
    public void refreshMcpTools() {
        mcpRuntimeService.refreshActiveTools();
    }
}
