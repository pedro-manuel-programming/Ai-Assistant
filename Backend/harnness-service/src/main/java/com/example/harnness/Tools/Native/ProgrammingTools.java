package com.example.harnness.Tools.Native;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.PathMatcher;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.ai.tool.function.FunctionToolCallback;
import org.springframework.stereotype.Component;

@Component
class ProgrammingTools {
    static final String LIST_FILES = "native_list_files";
    static final String READ_FILE = "native_read_file";
    static final int MAX_ENTRIES = 2000;
    static final int MAX_OUTPUT_BYTES = 65536;
    static final int MAX_LINES = 2000;

    private final RipgrepAccess access;

    ProgrammingTools(RipgrepAccess access) {
        this.access = access;
    }

    ToolCallback listFiles(Long userId, Long labId) {
        return FunctionToolCallback.builder(LIST_FILES, (Request request) -> list(userId, labId, request))
                .description("List files and directories in a registered lab path. Use glob to filter entries.")
                .inputType(Request.class)
                .build();
    }

    ToolCallback readFile(Long userId, Long labId) {
        return FunctionToolCallback.builder(READ_FILE, (ReadRequest request) -> read(userId, labId, request))
                .description("Read a bounded UTF-8 text file from a registered lab path with line numbers.")
                .inputType(ReadRequest.class)
                .build();
    }

    ListResult list(Long userId, Long labId, Request request) {
        if (request == null || request.path() == null || request.path().isBlank())
            throw new IllegalArgumentException("A path is required");
        RipgrepAccess.Authorization authorization = authorize(userId, labId, request.path());
        Path target = authorization.path();
        if (!Files.isDirectory(target)) return new ListResult(request.path(), false, List.of(entry(target, target)));
        if (request.isRecursive() && !authorization.recursive())
            throw new SecurityException("Subfolder access is not allowed for this path");

        int depth = request.isRecursive() ? Integer.MAX_VALUE : 1;
        PathMatcher matcher = matcher(request.glob());
        List<Entry> entries = new ArrayList<>();
        try (Stream<Path> paths = Files.walk(target, depth)) {
            paths.filter(path -> !path.equals(target))
                    .filter(path -> !Files.isSymbolicLink(path))
                    .filter(path -> matcher == null || matcher.matches(target.relativize(path)))
                    .limit(MAX_ENTRIES + 1L)
                    .sorted()
                    .forEach(path -> entries.add(entry(path, target)));
        } catch (IOException e) {
            throw new IllegalStateException("Unable to list the registered path");
        }
        boolean truncated = entries.size() > MAX_ENTRIES;
        if (truncated) entries.remove(entries.size() - 1);
        return new ListResult(request.path(), truncated, List.copyOf(entries));
    }

    ReadResult read(Long userId, Long labId, ReadRequest request) {
        if (request == null || request.path() == null || request.path().isBlank())
            throw new IllegalArgumentException("A path is required");
        RipgrepAccess.Authorization authorization = authorize(userId, labId, request.path());
        Path file = authorization.path();
        if (!Files.isRegularFile(file) || Files.isSymbolicLink(file))
            throw new IllegalArgumentException("The requested path is not a regular file");
        int startLine = request.startLine() == null ? 1 : request.startLine();
        int maxLines = request.maxLines() == null ? 400 : request.maxLines();
        if (startLine < 1 || maxLines < 1 || maxLines > MAX_LINES)
            throw new IllegalArgumentException(
                    "startLine must be positive and maxLines must be between 1 and " + MAX_LINES);

        StringBuilder output = new StringBuilder();
        boolean truncated = false;
        int lineNumber = 0;
        int included = 0;
        int outputBytes = 0;
        try (var reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            String line;
            while ((line = reader.readLine()) != null) {
                lineNumber++;
                if (lineNumber < startLine) continue;
                if (included >= maxLines) {
                    truncated = true;
                    break;
                }
                String numbered = lineNumber + ":" + line + "\n";
                byte[] bytes = numbered.getBytes(StandardCharsets.UTF_8);
                if (outputBytes + bytes.length > MAX_OUTPUT_BYTES) {
                    truncated = true;
                    break;
                }
                output.append(numbered);
                outputBytes += bytes.length;
                included++;
            }
        } catch (java.nio.charset.MalformedInputException e) {
            throw new IllegalArgumentException("The requested file is not valid UTF-8 text");
        } catch (IOException e) {
            throw new IllegalStateException("Unable to read the registered file");
        }
        return new ReadResult(request.path(), startLine, truncated, output.toString());
    }

    private static PathMatcher matcher(String glob) {
        if (glob == null || glob.isBlank()) return null;
        if (glob.length() > 512 || glob.contains("\0")) throw new IllegalArgumentException("Invalid glob");
        return Path.of(".").getFileSystem().getPathMatcher("glob:" + glob);
    }

    private RipgrepAccess.Authorization authorize(Long userId, Long labId, String path) {
        try {
            return access.authorize(userId, labId, path);
        } catch (IOException e) {
            throw new IllegalStateException("The registered path is unavailable");
        }
    }

    private static Entry entry(Path path, Path root) {
        String type = Files.isDirectory(path) ? "directory" : "file";
        long size;
        try {
            size = Files.isRegularFile(path) ? Files.size(path) : 0;
        } catch (IOException e) {
            size = 0;
        }
        return new Entry(root.relativize(path).toString().replace('\\', '/'), type, size);
    }

    record Request(
            @ToolParam(required = true) String path,
            @ToolParam(required = false) Boolean recursive,
            @ToolParam(required = false) String glob) {
        boolean isRecursive() {
            return Boolean.TRUE.equals(recursive);
        }
    }

    record ReadRequest(
            @ToolParam(required = true) String path,
            @ToolParam(required = false) Integer startLine,
            @ToolParam(required = false) Integer maxLines) {}

    record Entry(String path, String type, long sizeBytes) {}

    record ListResult(String path, boolean truncated, List<Entry> entries) {}

    record ReadResult(String path, int startLine, boolean truncated, String content) {}
}
