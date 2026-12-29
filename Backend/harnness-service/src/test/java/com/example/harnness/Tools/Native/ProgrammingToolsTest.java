package com.example.harnness.Tools.Native;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ProgrammingToolsTest {
    @TempDir
    Path root;

    private ProgrammingTools tools;
    private Path project;

    @BeforeEach
    void setup() throws IOException {
        project = Files.createDirectory(root.resolve("project"));
        Files.writeString(project.resolve("README.md"), "# Project\nsecond line\n");
        Files.createDirectories(project.resolve("src/main"));
        Files.writeString(project.resolve("src/main/App.java"), "class App {}\n");
        var access = mock(RipgrepAccess.class);
        when(access.authorize(1L, 2L, project.toString())).thenReturn(new RipgrepAccess.Authorization(project, true));
        when(access.authorize(1L, 2L, project.resolve("README.md").toString()))
                .thenReturn(new RipgrepAccess.Authorization(project.resolve("README.md"), true));
        tools = new ProgrammingTools(access);
    }

    @Test
    void listsEntriesWithGlobAndReadsNumberedLines() {
        var listing = tools.list(1L, 2L, new ProgrammingTools.Request(project.toString(), true, "**/*.java"));
        assertThat(listing.entries()).extracting(ProgrammingTools.Entry::path).containsExactly("src/main/App.java");

        var read = tools.read(
                1L,
                2L,
                new ProgrammingTools.ReadRequest(project.resolve("README.md").toString(), 2, 1));
        assertThat(read.content()).isEqualTo("2:second line\n");
        assertThat(read.truncated()).isFalse();
    }

    @Test
    void doesNotAllowRecursiveListingWhenAuthorizationDisallowsSubfolders() throws IOException {
        var access = mock(RipgrepAccess.class);
        when(access.authorize(1L, 2L, project.toString())).thenReturn(new RipgrepAccess.Authorization(project, false));
        var restricted = new ProgrammingTools(access);
        assertThatThrownBy(() -> restricted.list(1L, 2L, new ProgrammingTools.Request(project.toString(), true, null)))
                .isInstanceOf(SecurityException.class);
    }
}
