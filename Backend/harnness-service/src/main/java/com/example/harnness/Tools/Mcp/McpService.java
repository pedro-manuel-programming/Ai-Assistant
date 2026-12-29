package com.example.harnness.Tools.Mcp;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service("runtimeMcpService")
@RequiredArgsConstructor
public class McpService {

    private final McpPool mcpPool;
}
