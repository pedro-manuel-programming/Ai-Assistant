package com.example.harnness.Tools.Mcp.Contracts;

import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

@Builder
@Getter 
@Setter 
public class McpInputDto {
    String name, builder, args;
}
