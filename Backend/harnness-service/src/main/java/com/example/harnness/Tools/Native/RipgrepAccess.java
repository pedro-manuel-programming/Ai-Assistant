package com.example.harnness.Tools.Native;

import com.example.harnness.ProfileSettings.LabPath.LabPath;
import com.example.harnness.ProfileSettings.LabPath.LabPathService;
import com.example.harnness.ProfileSettings.LabPath.PathPermission;
import com.example.harnness.User.UserService;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

/** Lab rules narrow an operator-provisioned user share; they cannot grant server filesystem access. */
@Service
@RequiredArgsConstructor
class RipgrepAccess {
    private final LabPathService paths;
    private final UserService users;
    private final ObjectMapper mapper;
    private final Environment environment;

    List<LabPath> rules(Long userId, Long labId) {
        if (userId == null || labId == null) throw new SecurityException("A user and lab are required");
        return paths.findAll(userId, labId);
    }

    Authorization authorize(Long userId, Long labId, String requested) throws IOException {
        return authorize(userId, labId, requested, null, false);
    }

    Authorization authorize(Long userId, Long labId, String requested, String operation, boolean ask)
            throws IOException {
        return authorize(userId, labId, requested, operation, ask, false);
    }

    private Authorization authorize(
            Long userId, Long labId, String requested, String operation, boolean ask, boolean patch)
            throws IOException {
        var rules = rules(userId, labId);
        String prefix = "harnness.ripgrep.users." + userId;
        String root = environment.getProperty(prefix + ".root");
        if (root == null || root.isBlank()) throw new SecurityException("No local folder shared for this user");
        Path base = absolute(root);
        Path target = absolute(requested);
        if (!target.startsWith(base)) throw new SecurityException("Outside the shared folder");
        boolean registered = false;
        boolean recursive = false;
        var blocked = new java.util.ArrayList<String>();
        Path targetKey = comparisonKey(target);
        for (LabPath rule : rules) {
            Path path = absolute(rule.getPath());
            boolean inside = target.startsWith(path);
            boolean directFile = target.getParent() != null
                    && target.getParent().equals(path)
                    && (patch || (Files.isRegularFile(target) && !Files.isSymbolicLink(target)));
            if (inside && (!Boolean.FALSE.equals(rule.getAllowSubfolders()) || target.equals(path) || directFile)) {
                registered = true;
                if (!Boolean.FALSE.equals(rule.getAllowSubfolders())) recursive = true;
            }
            // A recursive search of an allowed parent also reads its blocked descendants.
            if (rule.getPermission() != PathPermission.ALLOWED) {
                Path key = comparisonKey(path);
                if (targetKey.startsWith(key) || key.startsWith(targetKey)) blocked.add(rule.getPath());
            }
        }
        if (!registered) throw new SecurityException("Path not registered for this lab");
        if (ask || !blocked.isEmpty()) {
            var original = snapshot(rules);
            String message = "Lab " + labId + ": " + (operation == null ? "ripgrep wants to search" : operation)
                    + " " + requested + (blocked.isEmpty() ? "" : ". Blocked paths: " + String.join(", ", blocked))
                    + ". Results will be sent to the model. Allow once?";
            Long id = users.sendNotification(
                    userId,
                    mapper.writeValueAsString(Map.of(
                            "type", "question-options", "message", message, "options", List.of("allow", "not allow"))));
            String answer = users.waitForNotification(userId, id);
            if (answer == null || !"allow".equalsIgnoreCase(answer.trim()))
                throw new SecurityException("Search denied");
            if (!original.equals(snapshot(rules(userId, labId)))) throw new SecurityException("Lab rules changed");
        }

        Path mount = Path.of(environment.getProperty(prefix + ".mount", root));
        if (!mount.isAbsolute()) throw new SecurityException("Invalid share configuration");
        Path folder = mount.toRealPath();
        Path local = folder.resolve(base.relativize(target));
        if (patch) {
            if (local.equals(folder)
                    || !local.getParent().toRealPath().equals(local.getParent())
                    || Files.isSymbolicLink(local)) throw new SecurityException("Invalid patch target");
            return new Authorization(local, false);
        }
        Path real = local.toRealPath();
        if (!real.startsWith(folder)
                || !real.equals(local)
                || !(Files.isDirectory(real) || Files.isRegularFile(real))) {
            throw new SecurityException("Only direct files and directories within the share are supported");
        }
        return new Authorization(real, recursive);
    }

    record Authorization(Path path, boolean recursive) {}

    Path patchTarget(Long user, Long lab, String logical, boolean preview) throws IOException {
        Path target = absolute(logical);
        if (!preview) {
            String writable = environment.getProperty("harnness.ripgrep.users." + user + ".patchroot");
            if (writable == null
                    || writable.isBlank()
                    || !target.startsWith(absolute(writable))
                    || target.equals(absolute(writable))) throw new SecurityException("PATCH_ROOT_NOT_ENABLED");
        }
        Path local =
                authorize(user, lab, logical, "Inspect for patch", false, true).path();
        if (!preview
                && (!Files.isWritable(local.getParent())
                        || Files.getFileStore(local.getParent()).isReadOnly()))
            throw new SecurityException("READ_ONLY_SHARE");
        return local;
    }

    void approvePatch(Long user, Long lab, String patch) {
        String message = "Lab " + lab + ": Apply these file changes once?\n\n" + patch;
        Long id = users.sendNotification(
                user,
                mapper.writeValueAsString(Map.of(
                        "type", "question-options", "message", message, "options", List.of("allow", "not allow"))));
        if (!"allow".equalsIgnoreCase(users.waitForNotification(user, id))) throw new SecurityException("PATCH_DENIED");
    }

    // Docker can expose a case-insensitive host filesystem even when the JVM runs on Linux.
    static Path comparisonKey(Path path) {
        return Path.of(
                Normalizer.normalize(path.toString(), Normalizer.Form.NFC).toUpperCase(Locale.ROOT));
    }

    static List<String> snapshot(List<LabPath> rules) {
        return rules.stream()
                .map(p -> p.getId() + ":" + p.getPermission() + ":" + p.getPath() + ":" + p.getAllowSubfolders())
                .toList();
    }

    private static Path absolute(String value) {
        if (value == null || value.isBlank() || value.chars().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("An absolute path is required");
        }
        // Map drive-qualified Windows paths in a Linux container onto a logical absolute path.
        if (java.io.File.separatorChar == '/' && value.matches("^[A-Za-z]:[\\\\/].*")) {
            value = "/" + value.replace('\\', '/');
        }
        Path path = Path.of(value);
        if (!path.isAbsolute() || !path.equals(path.normalize()))
            throw new IllegalArgumentException("Use an absolute path without . or ..");
        return path;
    }
}
