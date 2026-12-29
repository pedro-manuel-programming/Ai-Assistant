package com.example.harnness.Tools.Native;

import com.example.harnness.Models.Llm.DynamicToolSession;
import com.example.harnness.Models.Llm.ToolResultStore;
import com.example.harnness.Tools.Mcp.McpAppContext;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class NativeToolOrchestrator {
    private final ImageGenerationTools images;
    private final MathTools math;
    private final RetrievalTools retrieval;
    private final WebTools web;
    private final DiscoveryTools discovery;
    private final ComponentTools components;
    private final RipgrepTools ripgrep;
    private final ProgrammingTools programming;
    private final CommandTools commands;
    private final PatchTools patches;

    public List<ToolCallback> labTools(Long userId, Long labId, McpAppContext context, String modelCallId) {
        var owner = new CommandTools.Owner(userId, labId);
        return List.of(
                images.imageGenerationTool(userId, labId, context),
                images.imageModelsTool(userId),
                math.renderMath(context),
                retrieval.readMcpApp(context),
                web.web(modelCallId),
                web.images(),
                web.videos(),
                web.webFetch("native_web_fetch"),
                web.webFetch("native_web_fetch_url"),
                components.mediaComponent(),
                components.webComponent(),
                ripgrep.paths(userId, labId),
                ripgrep.search(userId, labId),
                programming.listFiles(userId, labId),
                programming.readFile(userId, labId),
                commands.runTool(owner),
                commands.statusTool(owner),
                commands.outputTool(owner),
                commands.cancelTool(owner),
                patches.tool(userId, labId));
    }

    /** These callbacks must remain available even when the lab catalog is pruned. */
    public List<ToolCallback> sessionTools(
            DynamicToolSession session, ToolResultStore results, Long userId, Long labId) {
        return List.of(
                discovery.list(session),
                discovery.load("native_load_tools", session),
                discovery.load("native_load_tool", session),
                retrieval.toolResult(results, commands, new CommandTools.Owner(userId, labId)));
    }
}
