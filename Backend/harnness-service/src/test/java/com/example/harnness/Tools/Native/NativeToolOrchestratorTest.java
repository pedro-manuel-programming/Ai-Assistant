package com.example.harnness.Tools.Native;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import com.example.harnness.Files.FileStorageService;
import com.example.harnness.Models.Images.ImageService;
import com.example.harnness.Models.Llm.DynamicToolSession;
import com.example.harnness.Models.Llm.ToolResultStore;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

class NativeToolOrchestratorTest {
    @Test
    void separatesLabCatalogFromAlwaysAvailableSessionTools() {
        var files = mock(FileStorageService.class);
        var mapper = new ObjectMapper();
        var tools = new NativeToolOrchestrator(
                new ImageGenerationTools(mock(ImageService.class), files, mapper, mock(NativeToolService.class)),
                new MathTools(),
                new RetrievalTools(files),
                new WebTools(mock(SearxngSearchService.class), mock(WebFetchService.class)),
                new DiscoveryTools(mapper),
                new ComponentTools(mapper),
                new RipgrepTools(mock(RipgrepAccess.class), "ripgrep/node_modules/@vscode"),
                new ProgrammingTools(mock(RipgrepAccess.class)),
                new CommandTools(mock(RipgrepAccess.class)),
                new PatchTools(mock(RipgrepAccess.class)));
        var catalog = tools.labTools(1L, 2L, null, "call-1");
        assertThat(catalog)
                .extracting(tool -> tool.getToolDefinition().name())
                .containsExactly(
                        "native_generate_image",
                        "native_list_image_models",
                        "native_render_math",
                        "native_read_mcp_app",
                        "native_search_web",
                        "native_search_images",
                        "native_search_videos",
                        "native_web_fetch",
                        "native_web_fetch_url",
                        "native_create_media_component",
                        "native_create_web_component",
                        "native_ripgrep_paths",
                        "native_ripgrep",
                        "native_list_files",
                        "native_read_file",
                        "native_run_command",
                        "native_process_status",
                        "native_process_output",
                        "native_process_cancel",
                        "native_apply_patch");
        assertThat(catalog.get(7).getToolDefinition().description())
                .contains("exact public HTTP(S) page", "format", "timeout");
        var session = tools.sessionTools(new DynamicToolSession(catalog), new ToolResultStore(), 1L, 2L);
        assertThat(session)
                .extracting(tool -> tool.getToolDefinition().name())
                .containsExactly(
                        "native_list_tools", "native_load_tools", "native_load_tool", "native_get_tool_result");
    }
}
