package com.example.harnness.Tools.Native;

import com.example.harnness.Models.Llm.Contracts.McpAppDto;
import com.example.harnness.Tools.Mcp.McpAppContext;
import java.util.Map;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.function.FunctionToolCallback;
import org.springframework.stereotype.Component;
import uk.ac.ed.ph.snuggletex.SnuggleEngine;
import uk.ac.ed.ph.snuggletex.SnuggleInput;
import uk.ac.ed.ph.snuggletex.SnuggleSession;

@Component
class MathTools {
    private final SnuggleEngine snuggleEngine = new SnuggleEngine();

    ToolCallback renderMath(McpAppContext appContext) {
        return FunctionToolCallback.builder(
                        "native_render_math", (MathRequest request) -> renderMath(request, appContext))
                .description(
                        "Render LaTeX mathematics in the user interface. Use this for equations, formulas, or mathematical expressions that should be displayed visually.")
                .inputType(MathRequest.class)
                .build();
    }

    private String renderMath(MathRequest request, McpAppContext appContext) {
        if (request == null || request.latex() == null || request.latex().isBlank()) {
            throw new IllegalArgumentException("LaTeX input is required");
        }
        try {
            String latex = normalizeMathInput(request.latex());
            SnuggleSession session = snuggleEngine.createSession();
            if (!session.parseInput(new SnuggleInput(latex))) {
                throw new IllegalArgumentException("Invalid LaTeX input: " + session.getErrors());
            }
            String html = styleMathPage(session.buildXMLString());
            String result = "Mathematics rendered successfully.";
            if (appContext != null) {
                appContext.set(
                        new McpAppDto(
                                null,
                                null,
                                "native",
                                "native_render_math",
                                "ui://native/render-math",
                                "text/html",
                                html,
                                null,
                                result,
                                Map.of("renderer", "SnuggleTeX")),
                        "native",
                        "native_render_math",
                        latex,
                        result);
            }
            return result;
        } catch (Exception exception) {
            throw new IllegalArgumentException("Unable to render LaTeX", exception);
        }
    }

    private String normalizeMathInput(String value) {
        String latex = value.trim();
        if (latex.contains("\\[") || latex.contains("\\(") || latex.contains("$") || latex.contains("\\begin{"))
            return latex;
        return "\\[" + latex + "\\]";
    }

    private String styleMathPage(String html) {
        return "<!doctype html><html><head><meta charset=\"utf-8\"><style>html,body{background:transparent!important;color:#e5e7eb!important;}body{margin:0;padding:1rem;font-family:system-ui,sans-serif;white-space:pre-wrap;}math{color:inherit;}</style></head><body>"
                + html + "</body></html>";
    }

    public record MathRequest(String latex) {}
}
