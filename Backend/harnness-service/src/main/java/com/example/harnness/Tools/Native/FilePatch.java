package com.example.harnness.Tools.Native;

import com.github.difflib.patch.ChangeDelta;
import com.github.difflib.patch.Chunk;
import com.github.difflib.patch.Patch;
import com.github.difflib.patch.PatchFailedException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

record FilePatch(String action, String path, String move, List<String> body) {
    static List<FilePatch> parse(String text) {
        if (text == null || text.length() > 32768 || text.indexOf('\0') >= 0) throw invalid();
        var lines = text.lines().toList();
        int end = lines.size() - 1;
        if (end < 2
                || !lines.get(0).equals("*** Begin Patch")
                || !lines.get(end).equals("*** End Patch")) throw invalid();
        var changes = new ArrayList<FilePatch>();
        int i = 1;
        while (i < end) {
            String header = lines.get(i++);
            if (!header.matches("\\*\\*\\* (Add|Update|Delete) File: .+") || changes.size() >= 16) throw invalid();
            String action = header.split(" ", 3)[1];
            String path = header.substring(header.indexOf(": ") + 2);
            String move = null;
            if (action.equals("Update") && lines.get(i).startsWith("*** Move to: "))
                move = lines.get(i++).substring("*** Move to: ".length());
            int start = i;
            while (i < end && !lines.get(i).startsWith("*** ")) i++;
            var body = lines.subList(start, i);
            if (action.equals("Delete") && !body.isEmpty()) throw invalid();
            if (action.equals("Add") && body.stream().anyMatch(s -> !s.startsWith("+"))) throw invalid();
            if (action.equals("Update") && move == null && body.isEmpty()) throw invalid();
            changes.add(new FilePatch(action, path, move, body));
        }
        return changes;
    }

    String apply(String original) {
        if (action.equals("Delete")) return null;
        if (action.equals("Add")) {
            var added = new StringBuilder();
            body.forEach(line -> added.append(line.substring(1)).append('\n'));
            return added.toString();
        }
        if (body.isEmpty()) return original;
        String separator = original.contains("\r\n") ? "\r\n" : "\n";
        String normalized = original.replace("\r\n", "\n");
        if (normalized.contains("\r") || !normalized.replace("\n", separator).equals(original))
            throw new IllegalArgumentException("UNSUPPORTED_LINE_ENDINGS");
        var lines = original.lines().toList();
        var patch = new Patch<String>();
        int i = 0, minimum = 0;
        while (i < body.size()) {
            if (!body.get(i++).equals("@@")) throw invalid();
            var before = new ArrayList<String>();
            var after = new ArrayList<String>();
            while (i < body.size() && !body.get(i).equals("@@")) {
                String line = body.get(i++);
                if (line.isEmpty() || " +-".indexOf(line.charAt(0)) < 0) throw invalid();
                if (!line.startsWith("+")) before.add(line.substring(1));
                if (!line.startsWith("-")) after.add(line.substring(1));
            }
            if (before.isEmpty() || before.equals(after) || patch.getDeltas().size() >= 64) throw invalid();
            int at = Collections.indexOfSubList(lines, before);
            if (at < minimum || at != Collections.lastIndexOfSubList(lines, before))
                throw new IllegalArgumentException("CONFLICT: missing, ambiguous or overlapping context in " + path);
            minimum = at + before.size();
            patch.addDelta(new ChangeDelta<>(new Chunk<>(at, before), new Chunk<>(at, after)));
        }
        try {
            var updated = patch.applyTo(lines);
            return String.join(separator, updated) + (!updated.isEmpty() && original.endsWith("\n") ? separator : "");
        } catch (PatchFailedException e) {
            throw new IllegalArgumentException("CONFLICT: " + path);
        }
    }

    private static IllegalArgumentException invalid() {
        return new IllegalArgumentException("INVALID_PATCH: use Add/Update/Delete File headers and exact @@ hunks");
    }
}
