package com.example.harnness.Tools.Native;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.example.harnness.ProfileSettings.LabPath.LabPath;
import com.example.harnness.ProfileSettings.LabPath.LabPathService;
import com.example.harnness.ProfileSettings.LabPath.PathPermission;
import com.example.harnness.User.UserService;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.env.MockEnvironment;
import tools.jackson.databind.ObjectMapper;

class RipgrepToolsTest {
    @TempDir
    Path share;

    private final LabPathService paths = mock(LabPathService.class);
    private final UserService users = mock(UserService.class);
    private final ObjectMapper mapper = new ObjectMapper();
    private final MockEnvironment env = new MockEnvironment();
    private RipgrepTools tools;
    private Path project;

    @BeforeEach
    void setup() throws IOException {
        project = Files.createDirectory(share.resolve("project"));
        Files.writeString(project.resolve("hello.txt"), "hello\nHello again\n");
        env.setProperty("harnness.ripgrep.users.1.root", share.toString());
        tools = new RipgrepTools(
                new RipgrepAccess(paths, users, mapper, env),
                System.getenv().getOrDefault("HARNNESS_RIPGREP_BINARIES", "ripgrep/node_modules/@vscode"));
        when(paths.findAll(1L, 2L)).thenReturn(List.of(rule(project, PathPermission.ALLOWED)));
    }

    private LabPath rule(Path path, PathPermission permission) {
        LabPath rule = new LabPath();
        rule.setPath(path.toString());
        rule.setPermission(permission);
        return rule;
    }

    private RipgrepTools.Result search(Path target) {
        return tools.run(
                1L,
                2L,
                new RipgrepTools.Request(
                        target.toString(), List.of("hello"), List.of("--ignore-case", "--line-number")));
    }

    @Test
    void searchFilesAndCountWithRealBinary() {
        var result = search(project);
        assertThat(result.exitCode()).isZero();
        assertThat(result.output()).contains("hello.txt:1:hello", "hello.txt:2:Hello again");
        assertThat(tools.run(
                                1L,
                                2L,
                                new RipgrepTools.Request(project.toString(), null, List.of("--files", "--glob=*.txt")))
                        .output())
                .contains("hello.txt");
        var input = new RipgrepTools.Request(project.toString(), List.of("hello"), List.of("--count"));
        assertThat(tools.search(1L, 2L).call(mapper.writeValueAsString(input))).contains("hello.txt:1");
        assertThat(tools.paths(1L, 2L).call("{}")).contains("allowed");
        verifyNoInteractions(users);
    }

    @Test
    void blockedDescendantRequiresOneTimeApprovalEvenForParentSearch() {
        Path file = project.resolve("hello.txt");
        when(paths.findAll(1L, 2L))
                .thenReturn(List.of(rule(project, PathPermission.ALLOWED), rule(file, PathPermission.BLOCKED)));
        when(users.sendNotification(eq(1L), contains("question-options"))).thenReturn(7L);
        when(users.waitForNotification(1L, 7L)).thenReturn("deny", "allow", "-1");
        assertThatThrownBy(() -> search(project)).isInstanceOf(SecurityException.class);
        assertThat(search(file).output()).contains("Hello again");
        assertThatThrownBy(() -> search(file)).isInstanceOf(SecurityException.class);
        verify(users, times(3)).waitForNotification(1L, 7L);
    }

    @Test
    void windowsShareMapsToLocalMountAndDoesNotExtendToOtherAccounts() {
        env.setProperty("harnness.ripgrep.users.1.root", "C:\\Work");
        env.setProperty("harnness.ripgrep.users.1.mount", share.toString());
        var rule = rule(project, PathPermission.ALLOWED);
        rule.setPath("C:\\Work\\project");
        when(paths.findAll(1L, 2L)).thenReturn(List.of(rule));
        var query = new RipgrepTools.Request(rule.getPath(), List.of("hello"), null);
        assertThat(tools.run(1L, 2L, query).output()).contains("hello");
        assertThatThrownBy(() -> tools.run(3L, 2L, query)).isInstanceOf(SecurityException.class);
        assertThatThrownBy(() -> tools.run(1L, 3L, query)).isInstanceOf(SecurityException.class);
    }

    @Test
    void changedRulesInvalidatePendingApproval() {
        var blocked = rule(project, PathPermission.BLOCKED);
        when(paths.findAll(1L, 2L)).thenReturn(List.of(blocked)).thenReturn(List.of());
        when(users.sendNotification(eq(1L), anyString())).thenReturn(9L);
        when(users.waitForNotification(1L, 9L)).thenReturn("allow");
        assertThatThrownBy(() -> search(project.resolve("hello.txt")))
                .isInstanceOf(SecurityException.class)
                .hasMessage("Lab rules changed");
    }

    @Test
    void limitsOutputAndDistinguishesNoMatches() throws IOException {
        Files.writeString(project.resolve("huge.txt"), "hello\n".repeat(30000));
        var result = search(project);
        assertThat(result.truncated()).isTrue();
        assertThat(result.output().length()).isLessThanOrEqualTo(65536);
        var none = new RipgrepTools.Request(project.toString(), List.of("absent"), null);
        assertThat(tools.run(1L, 2L, none).exitCode()).isEqualTo(1);
    }

    @Test
    void rejectsUnregisteredTraversalSymlinksAndUnsafeFlags() throws IOException {
        assertThatThrownBy(() -> search(share.resolve("project-other"))).isInstanceOf(SecurityException.class);
        assertThatThrownBy(() -> search(project.resolve("../outside"))).isInstanceOf(IllegalArgumentException.class);
        if (!System.getProperty("os.name").startsWith("Windows")) {
            Path outside = Files.writeString(share.resolve("outside"), "hello outside");
            Path link = Files.createSymbolicLink(project.resolve("link"), outside);
            assertThatThrownBy(() -> search(link)).isInstanceOf(SecurityException.class);
            assertThat(search(project).output()).doesNotContain("outside");
        }
        for (String flag :
                List.of("--pre=cat", "--follow", "--file=outside", "--ignore-file=x", "--search-zip", "../")) {
            assertThatThrownBy(() -> tools.run(
                            1L, 2L, new RipgrepTools.Request(project.toString(), List.of("hello"), List.of(flag))))
                    .isInstanceOf(IllegalArgumentException.class);
        }
        verifyNoInteractions(users);
    }
}
