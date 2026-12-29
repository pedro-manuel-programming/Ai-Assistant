package com.example.harnness.Tools.Native;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

class ComponentToolsTest {
    private final ComponentTools tools = new ComponentTools(new ObjectMapper());

    @Test
    void createsImageAndVideoComponents() {
        var tool = tools.mediaComponent();

        assertThat(tool.call("{\"type\":\"image\",\"url\":\"https://example.test/image.png\"}"))
                .contains("<arcp componentName=\\\"image\\\">")
                .contains("{\\\"url\\\":\\\"https://example.test/image.png\\\"}")
                .contains("<arcp/>");
        assertThat(
                        tool.call(
                                "{\"type\":\"image\",\"urls\":[\"https://example.test/one.png\",\"https://example.test/two.png\"]}"))
                .contains("\\\"images\\\"")
                .contains("https://example.test/one.png")
                .contains("https://example.test/two.png");
        assertThat(tool.call("{\"type\":\"video\",\"url\":\"https://example.test/video.mp4\"}"))
                .contains("componentName=\\\"video\\\"")
                .contains("https://example.test/video.mp4")
                .contains("<arcp/>");
    }

    @Test
    void createsEscapedWebComponentProperties() {
        String result = tools.webComponent()
                .call(
                        "{\"reactOn\":true,\"jsOn\":true,\"width\":80,\"height\":50,\"code\":\"const x = \\\"hello\\\";\"}");

        assertThat(result)
                .contains("<arcp componentName=\\\"react\\\">")
                .contains("\\\"width\\\":80")
                .contains("hello")
                .contains("<arcp/>");
    }
}
