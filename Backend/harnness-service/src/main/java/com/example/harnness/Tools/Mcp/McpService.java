package com.example.harnness.Tools.Mcp;

import org.springframework.stereotype.Service;

import lombok.RequiredArgsConstructor;

@Service("runtimeMcpService")
@RequiredArgsConstructor
public class McpService {

    private final McpPool mcpPool;

}
