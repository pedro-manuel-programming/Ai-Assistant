package com.example.harnness.Tools.Mcp.Contracts;

import java.util.HashMap;
import java.util.Map;
import lombok.Builder;
import lombok.Builder.Default;
import lombok.Getter;
import lombok.Setter;

@Builder
@Getter
@Setter
public class RemoteMcpInputDto {
    private String name;
    private String url;

    @Default
    private RemoteMcpTransport transport = RemoteMcpTransport.SSE;

    @Default
    private Map<String, String> headers = new HashMap<>();
}
