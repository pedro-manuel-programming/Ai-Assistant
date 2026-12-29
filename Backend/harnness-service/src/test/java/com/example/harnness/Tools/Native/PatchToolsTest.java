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

class PatchToolsTest {
    @TempDir
    Path root;

    private final UserService users = mock(UserService.class);
    private final LabPath rule = new LabPath();
    private final MockEnvironment env = new MockEnvironment();
    private final ObjectMapper mapper = new ObjectMapper();
    private PatchTools tools;
    private Path file;
    private static final String EDIT = "*** Update File: a.txt\n@@\n-first\n+updated\n";

    @BeforeEach
    void setup() throws IOException {
        var paths = mock(LabPathService.class);
        rule.setPath("/workspace/demo");
        rule.setPermission(PathPermission.ALLOWED);
        when(paths.findAll(1L, 2L)).thenReturn(List.of(rule));
        env.setProperty("harnness.ripgrep.users.1.root", "/workspace");
        env.setProperty("harnness.ripgrep.users.1.mount", root.toString());
        env.setProperty("harnness.ripgrep.users.1.patchroot", rule.getPath());
        file = Files.writeString(
                Files.createDirectory(root.resolve("demo")).resolve("a.txt"), "first\r\nsecond\r\nthird");
        tools = new PatchTools(new RipgrepAccess(paths, users, mapper, env));
        when(users.sendNotification(eq(1L), anyString())).thenReturn(7L);
        when(users.waitForNotification(1L, 7L)).thenReturn("allow");
    }

    private PatchTools.Request request(String body, Boolean preview) {
        return new PatchTools.Request(rule.getPath(), "*** Begin Patch\n" + body + "*** End Patch", preview);
    }

    @Test
    void previewByDefaultEvenWithoutWriteRoot() throws IOException {
        env.setProperty("harnness.ripgrep.users.1.patchroot", "");
        assertThat(tools.tool(1L, 2L).call(mapper.writeValueAsString(request(EDIT, null))))
                .contains("preview");
        assertThat(tools.run(1L, 2L, request(EDIT, false)).message()).isEqualTo("PATCH_ROOT_NOT_ENABLED");
        assertThat(Files.readString(file)).startsWith("first");
        verifyNoInteractions(users);
    }

    @Test
    void inspectionApprovalDoesNotAuthorizeWrites() throws IOException {
        rule.setPermission(PathPermission.BLOCKED);
        when(users.waitForNotification(1L, 7L)).thenReturn("allow", "deny", "allow", "allow");
        assertThat(tools.run(1L, 2L, request(EDIT, false)).message()).isEqualTo("PATCH_DENIED");
        assertThat(Files.readString(file)).startsWith("first");
        var permissions = Files.getPosixFilePermissions(file);
        assertThat(tools.run(1L, 2L, request(EDIT, false)).applied()).isTrue();
        assertThat(Files.readString(file)).isEqualTo("updated\r\nsecond\r\nthird");
        assertThat(Files.getPosixFilePermissions(file)).isEqualTo(permissions);
        verify(users, times(4)).waitForNotification(1L, 7L);
    }

    @Test
    void appliesMultipleHunksMoveCreateAndDelete() throws IOException {
        Files.writeString(file.resolveSibling("remove"), "bye");
        var patch = EDIT.replace("@@", "*** Move to: b.txt\n@@")
                + "@@\n-third\n+last\n*** Add File: new\n+hello\n*** Delete File: remove\n";
        var result = tools.run(1L, 2L, request(patch, false));
        assertThat(result.applied()).as(result.toString()).isTrue();
        assertThat(file).doesNotExist();
        assertThat(file.resolveSibling("remove")).doesNotExist();
        assertThat(Files.readString(file.resolveSibling("b.txt"))).isEqualTo("updated\r\nsecond\r\nlast");
        assertThat(Files.readString(file.resolveSibling("new"))).isEqualTo("hello\n");
        verify(users).sendNotification(eq(1L), contains("*** Delete File: remove"));
    }

    @Test
    void refusesAmbiguousOrMissingContextBeforeWritingAnything() throws IOException {
        Files.writeString(file.resolveSibling("dup"), "x\nx\n");
        for (String old : List.of("x", "missing")) {
            var result = tools.run(1L, 2L, request(EDIT + "*** Update File: dup\n@@\n-" + old + "\n+y\n", false));
            assertThat(result.status()).isEqualTo("conflict");
        }
        assertThat(Files.readString(file)).startsWith("first");
        verifyNoInteractions(users);
    }

    @Test
    void checksBothMoveTargetsAndRejectsLinksAndTraversal() throws IOException {
        rule.setAllowSubfolders(false);
        Files.createDirectory(file.resolveSibling("child"));
        Files.createSymbolicLink(file.resolveSibling("link"), root);
        for (var path : List.of("../outside", "/etc/file", "child/b", "link/b", ".git/config")) {
            assertThat(tools.run(1L, 2L, request("*** Update File: a.txt\n*** Move to: " + path + "\n", false))
                            .applied())
                    .isFalse();
        }
        rule.setAllowSubfolders(true);
        assertThat(tools.run(1L, 2L, request("*** Add File: link/b\n+x\n", false))
                        .applied())
                .isFalse();
        assertThat(tools.run(1L, 3L, request(EDIT, false)).applied()).isFalse();
        verifyNoInteractions(users);
    }

    @Test
    void rechecksRulesAndContentAfterApproval() throws IOException {
        when(users.waitForNotification(1L, 7L)).thenReturn("deny").thenAnswer(i -> {
            Files.writeString(file, "external");
            return "allow";
        });
        assertThat(tools.run(1L, 2L, request(EDIT, false)).message()).isEqualTo("PATCH_DENIED");
        assertThat(tools.run(1L, 2L, request(EDIT, false)).status()).isEqualTo("conflict");
        doAnswer(i -> {
                    rule.setPermission(PathPermission.BLOCKED);
                    return "allow";
                })
                .when(users)
                .waitForNotification(1L, 7L);
        assertThat(tools.run(1L, 2L, request("*** Delete File: a.txt\n", false)).message())
                .isEqualTo("LAB_RULES_CHANGED");
        assertThat(Files.readString(file)).isEqualTo("external");
    }

    @Test
    void rollsBackWhenLaterDestinationAppears() throws IOException {
        var newFile = file.resolveSibling("created");
        var state = new PatchTools.State("new", null);
        var changes = List.of(
                new PatchTools.Change("created", newFile, null, state),
                new PatchTools.Change("a.txt", file, null, state));
        assertThatThrownBy(() -> PatchTools.commit(changes)).hasMessageContaining("CONFLICT: a.txt");
        assertThat(newFile).doesNotExist();
        assertThat(Files.readString(file)).startsWith("first");
    }
}
