package com.example.harnness.Tools.Native;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.example.harnness.Models.Llm.ToolResultStore;
import com.example.harnness.ProfileSettings.LabPath.LabPath;
import com.example.harnness.ProfileSettings.LabPath.LabPathService;
import com.example.harnness.ProfileSettings.LabPath.PathPermission;
import com.example.harnness.User.UserService;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.env.MockEnvironment;
import tools.jackson.databind.ObjectMapper;

class CommandToolsTest {
    @TempDir
    Path root;

    final Clock clock = mock(Clock.class);
    final UserService users = mock(UserService.class);
    final CommandTools.Owner owner = new CommandTools.Owner(1L, 2L);
    final LabPath rule = new LabPath();
    CommandTools tools;

    @BeforeEach
    void setup() throws IOException {
        when(clock.instant()).thenReturn(Instant.EPOCH);
        var paths = mock(LabPathService.class);
        rule.setPath("/workspace/demo");
        rule.setPermission(PathPermission.ALLOWED);
        when(paths.findAll(1L, 2L)).thenReturn(List.of(rule));
        var env = new MockEnvironment()
                .withProperty("harnness.ripgrep.users.1.root", "/workspace")
                .withProperty("harnness.ripgrep.users.1.mount", root.toString());
        tools = new CommandTools(new RipgrepAccess(paths, users, new ObjectMapper(), env), clock);
        Files.writeString(Files.createDirectory(root.resolve("demo")).resolve("log.txt"), "abcdefghij");
    }

    @AfterEach
    void close() {
        tools.close();
    }

    @Test
    void retrievesCompletedPagesAcrossSessionsUntilOneHour() {
        var result = tools.run(
                owner, new CommandTools.Run("cat", rule.getPath(), "read", List.of("log.txt"), 3, null, null));
        assertThat(result.status()).isEqualTo("completed");
        assertThat(result.stdout().content()).isEqualTo("abcdefghij");
        var latest = tools.output(owner, new CommandTools.Output(result.processId(), null, null, 4), true)
                .stdout();
        assertThat(latest.content()).isEqualTo("ghij");
        var prior = tools.output(
                        owner, new CommandTools.Output(result.processId(), null, latest.previousCursor(), 4), true)
                .stdout();
        assertThat(prior.content()).isEqualTo("cdef");
        when(clock.instant()).thenReturn(Instant.EPOCH.plusSeconds(3599));
        var retrieval = new RetrievalTools(null).toolResult(new ToolResultStore(), tools, owner);
        String request = "{\"resultId\":\"" + result.resultId() + "\",\"cursor\":\"start\",\"maxCharacters\":4}";
        assertThat(retrieval.call(request)).contains("abcd").doesNotContain("efgh");
        when(clock.instant()).thenReturn(Instant.EPOCH.plusSeconds(3600));
        assertThat(retrieval.call(request)).contains("EXPIRED");
    }

    @Test
    void exposesAuthoritativeMetadataForFutureContext() {
        var result =
                tools.run(owner, new CommandTools.Run("pwd", rule.getPath(), "show directory", null, 1, null, null));
        assertThat(tools.contextFor(1L, 2L)).contains(result.processId(), "resultId=" + result.resultId(), "completed");
        assertThat(CommandTools.metadata("{\"processId\":\"proc-1\",\"nextCursor\":\"after:4\",\"hasMore\":true}"))
                .contains("processId=proc-1", "nextCursor=after:4", "hasMore=true");
    }

    @Test
    void waitIsNotLifetimeAndOtherLabsCannotReadOrStop() {
        var result = tools.run(
                owner, new CommandTools.Run("sleep", rule.getPath(), "wait", List.of("20"), 0, "background", 30));
        assertThat(result.status()).isEqualTo("running");
        String request = "{\"processId\":\"" + result.processId() + "\"}";
        assertThat(tools.outputTool(new CommandTools.Owner(1L, 3L)).call(request))
                .contains("NOT_FOUND");
        assertThat(tools.cancelTool(new CommandTools.Owner(2L, 2L)).call(request))
                .contains("NOT_FOUND");
        assertThat(tools.statusTool(owner).call(request)).contains("running");
        assertThat(tools.cancelTool(owner).call(request)).contains("cancelled");
    }

    @Test
    void enforcesTimeoutAndApproval() {
        var timed = tools.run(owner, new CommandTools.Run("sleep", rule.getPath(), "wait", List.of("10"), 4, null, 1));
        assertThat(timed.status()).isEqualTo("timed_out");
        when(users.sendNotification(eq(1L), contains("until_app_stops"))).thenReturn(9L);
        when(users.waitForNotification(1L, 9L)).thenReturn("deny", "allow");
        var request = new CommandTools.Run(
                "tail", rule.getPath(), "watch", List.of("-f", "log.txt"), 0, "until_app_stops", null);
        assertThatThrownBy(() -> tools.run(owner, request)).isInstanceOf(SecurityException.class);
        var live = tools.run(owner, request);
        var job = tools.lookup(owner, live.processId());
        assertThat(job.await(1).stdout().content()).isEqualTo("abcdefghij");
        tools.close();
        assertThat(job.await(2).status()).isEqualTo("terminated");
    }

    @Test
    void rejectsUnknownCommandsTraversalLinksAndBlockedRequests() throws IOException {
        Files.createSymbolicLink(root.resolve("demo/link"), root.resolve("demo/log.txt"));
        for (String arg : List.of("../log.txt", "link", "--help", "a;pwd")) {
            assertThatThrownBy(() -> tools.run(
                            owner, new CommandTools.Run("cat", rule.getPath(), "read", List.of(arg), 1, null, null)))
                    .isInstanceOf(SecurityException.class);
        }
        assertThat(tools.runTool(owner)
                        .call("{\"command\":\"sh\",\"workingDirectory\":\"/workspace/demo\",\"intent\":\"read\"}"))
                .contains("COMMAND_NOT_ALLOWED");
        rule.setPermission(PathPermission.BLOCKED);
        assertThatThrownBy(
                        () -> tools.run(owner, new CommandTools.Run("ls", rule.getPath(), "list", null, 1, null, null)))
                .isInstanceOf(SecurityException.class);
        verify(users).sendNotification(eq(1L), contains("Run read-only command ls"));
    }

    @Test
    void largeOutputRetainsTailAndSignalsLostHistory() throws IOException {
        Files.writeString(root.resolve("demo/log.txt"), "x".repeat(300000) + "last");
        var result = tools.run(
                owner, new CommandTools.Run("cat", rule.getPath(), "read", List.of("log.txt"), 3, null, null));
        assertThat(result.stdout().content()).hasSize(4000).endsWith("last");
        assertThat(result.stdout().historyDropped()).isTrue();
        assertThatThrownBy(() ->
                        tools.output(owner, new CommandTools.Output(result.processId(), null, "after:1", 4), true))
                .hasMessage("CURSOR_EXPIRED");
    }
}
