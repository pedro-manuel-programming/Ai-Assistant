package com.example.harnness.Tools.Native;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFilePermission;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.ai.tool.function.FunctionToolCallback;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class PatchTools {
    static final String NAME = "native_apply_patch";
    static final String DESCRIPTION =
            """
            Preview or apply UTF-8 edits in a registered absolute workingDirectory. dryRun defaults to true.
            Pass dryRun=false only for requested edits; writes require a writable patch root and one-time approval.
            Use relative paths with existing parents, up to 16 operations and 32768 characters. Example patch:
            *** Begin Patch
            *** Update File: src/App.java
            @@
            -old line
            +new line
            *** End Patch
            Each @@ hunk requires unique exact old lines; prefix unchanged context with one space.
            Also supports *** Add File: path with +lines, *** Delete File: path, or *** Move to: newpath
            immediately after Update File. Never report preview, rejection or conflict as applied.""";
    private static final int LIMIT = 512 * 1024;
    private final RipgrepAccess access;

    public record Request(String workingDirectory, String patch, @ToolParam(required = false) Boolean dryRun) {}

    public record Result(
            String status, boolean applied, List<String> files, int insertions, int deletions, String message) {}

    record State(String text, Set<PosixFilePermission> permissions) {}

    record Change(String name, Path target, State before, State after) {}

    ToolCallback tool(Long user, Long lab) {
        return FunctionToolCallback.builder(NAME, (Request request) -> run(user, lab, request))
                .description(DESCRIPTION)
                .inputType(Request.class)
                .build();
    }

    Result run(Long user, Long lab, Request request) {
        try {
            boolean preview = !Boolean.FALSE.equals(request.dryRun());
            var edits = FilePatch.parse(request.patch());
            Path base = Path.of(Objects.requireNonNullElse(request.workingDirectory(), ""));
            if (!base.isAbsolute() || !base.equals(base.normalize())) throw new SecurityException("INVALID_DIRECTORY");
            var rules = RipgrepAccess.snapshot(access.rules(user, lab));
            var seen = new HashSet<Path>();
            var changes = new ArrayList<Change>();
            int inserted = 0, deleted = 0;
            for (var edit : edits) {
                Path file = resolve(user, lab, base, edit.path(), preview, seen);
                State before = read(file);
                if (edit.action().equals("Add") != (before == null)) throw conflict(edit.path());
                String text = edit.apply(before == null ? "" : before.text());
                if (text != null && text.getBytes(StandardCharsets.UTF_8).length > LIMIT)
                    throw new IllegalArgumentException("FILE_TOO_LARGE");
                State after = text == null ? null : new State(text, before == null ? null : before.permissions());
                inserted += (int)
                        edit.body().stream().filter(s -> s.startsWith("+")).count();
                deleted += after == null
                        ? (int) before.text().lines().count()
                        : (int) edit.body().stream()
                                .filter(s -> s.startsWith("-"))
                                .count();
                if (edit.move() != null) {
                    Path dest = resolve(user, lab, base, edit.move(), preview, seen);
                    if (read(dest) != null) throw conflict(edit.move());
                    changes.add(new Change(edit.move(), dest, null, after));
                    after = null;
                }
                changes.add(new Change(edit.path(), file, before, after));
            }
            var names = changes.stream().map(Change::name).toList();
            if (preview)
                return new Result("preview", false, names, inserted, deleted, "Context matched. No files changed.");
            access.approvePatch(user, lab, "Directory: " + base + "\n" + request.patch());
            synchronized (this) {
                if (!rules.equals(RipgrepAccess.snapshot(access.rules(user, lab))))
                    throw new SecurityException("LAB_RULES_CHANGED");
                for (Change change : changes) check(change, change.before());
                commit(changes);
            }
            return new Result("applied", true, names, inserted, deleted, "Patch applied");
        } catch (IllegalArgumentException | SecurityException e) {
            String reason = Objects.toString(e.getMessage(), "INVALID_PATCH");
            return new Result(reason.startsWith("CONFLICT") ? "conflict" : "rejected", false, List.of(), 0, 0, reason);
        } catch (IOException e) {
            return new Result(
                    e.getSuppressed().length == 0 ? "io_error" : "rollback_failed",
                    false,
                    List.of(),
                    0,
                    0,
                    "Patch failed. Inspect target files before retrying.");
        }
    }

    private Path resolve(Long user, Long lab, Path base, String name, boolean preview, Set<Path> seen)
            throws IOException {
        Path relative = Path.of(name);
        if (name.isBlank()
                || !name.equals(name.strip())
                || relative.isAbsolute()
                || name.contains("\\")
                || !relative.normalize().equals(relative)
                || name.chars().anyMatch(Character::isISOControl)) throw new SecurityException("INVALID_PATCH_PATH");
        for (Path component : base.resolve(relative))
            if (component.toString().equalsIgnoreCase(".git")) throw new SecurityException("PROTECTED_PATH");
        Path local = access.patchTarget(user, lab, base.resolve(relative).toString(), preview);
        if (!seen.add(RipgrepAccess.comparisonKey(local))) throw conflict(name);
        return local;
    }

    private static IllegalArgumentException conflict(String name) {
        return new IllegalArgumentException("CONFLICT: " + name);
    }

    private static State read(Path path) throws IOException {
        if (!path.getParent().toRealPath().equals(path.getParent())) throw new SecurityException("INVALID_PARENT");
        if (Files.notExists(path, LinkOption.NOFOLLOW_LINKS)) return null;
        if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) throw new SecurityException("NOT_REGULAR_FILE");
        try (var input = Files.newInputStream(path, LinkOption.NOFOLLOW_LINKS)) {
            byte[] bytes = input.readNBytes(LIMIT + 1);
            if (bytes.length > LIMIT) throw new IllegalArgumentException("FILE_TOO_LARGE");
            String text = StandardCharsets.UTF_8
                    .newDecoder()
                    .decode(ByteBuffer.wrap(bytes))
                    .toString();
            if (text.indexOf('\0') >= 0) throw new IllegalArgumentException("NOT_TEXT");
            return new State(text, Files.getPosixFilePermissions(path, LinkOption.NOFOLLOW_LINKS));
        }
    }

    private static void check(Change change, State expected) throws IOException {
        State current = read(change.target());
        if (expected == null
                ? current != null
                : current == null
                        || !expected.text().equals(current.text())
                        || (expected.permissions() != null
                                && !expected.permissions().equals(current.permissions())))
            throw conflict(change.name());
    }

    static void commit(List<Change> changes) throws IOException {
        int written = 0;
        try {
            for (Change change : changes) {
                replace(change, change.before(), change.after());
                written++;
            }
        } catch (IOException | RuntimeException failure) {
            var error = new IOException("Patch commit failed", failure);
            while (written > 0) {
                Change change = changes.get(--written);
                try {
                    replace(change, change.after(), change.before());
                } catch (IOException | RuntimeException rollback) {
                    error.addSuppressed(rollback);
                }
            }
            if (error.getSuppressed().length == 0 && failure instanceof IllegalArgumentException conflict)
                throw conflict;
            throw error;
        }
    }

    private static void replace(Change change, State expected, State next) throws IOException {
        Path target = change.target();
        check(change, expected);
        if (next == null) {
            Files.delete(target);
            return;
        }
        Path temp = Files.createTempFile(target.getParent(), ".harnness-", ".tmp");
        try {
            Files.writeString(temp, next.text(), LinkOption.NOFOLLOW_LINKS, java.nio.file.StandardOpenOption.WRITE);
            if (next.permissions() != null) Files.setPosixFilePermissions(temp, next.permissions());
            check(change, expected);
            if (expected == null) Files.createLink(target, temp);
            else Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temp);
        }
    }
}
