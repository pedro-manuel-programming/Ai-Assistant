package com.example.harnness.Tools.Mcp.Status;

import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.harnness.ProfileSettings.ProfileSettings;
import com.example.harnness.ProfileSettings.ProfileSettingsRepo;
import com.example.harnness.ProfileSettings.Mcp.Mcp;
import com.example.harnness.ProfileSettings.Mcp.enums.McpLoadPolicy;
import com.example.harnness.User.UserRepo;
import com.example.harnness.Tools.Mcp.McpPool;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class McpRuntimeService {

    private static final Logger log = LoggerFactory.getLogger(McpRuntimeService.class);

    private final ProfileSettingsRepo profileSettingsRepo;
    private final UserRepo userRepo;
    private final McpPool mcpPool;
    private final Map<String, Integer> retryAttempts = new ConcurrentHashMap<>();
    private final Map<String, Instant> retryAfter = new ConcurrentHashMap<>();
    private final Map<String, Mcp> failedMcps = new ConcurrentHashMap<>();
    private final Map<String, String> failedUsers = new ConcurrentHashMap<>();
    private final Map<String, McpStatusDto> statuses = new ConcurrentHashMap<>();

    @Transactional(readOnly = true)
    public void startEagerMcps() {
        Set<Long> loaded = new HashSet<>();
        profileSettingsRepo.findAll().forEach(profile -> profile.getMcps().stream()
                .filter(Mcp::isEnabled)
                .filter(mcp -> mcp.getLoadPolicy() == McpLoadPolicy.EAGER)
                .filter(mcp -> mcp.getId() == null || loaded.add(mcp.getId()))
                .forEach(mcp -> load(profile, mcp)));
    }

    @Transactional(readOnly = true)
    public List<ToolCallback> getToolsForProfile(String email, String profileName) {
        Long userId = userRepo.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("User not found: " + email))
                .getId();
        String selectedProfile = profileName == null || profileName.isBlank()
                ? com.example.harnness.User.UserService.DEFAULT_PROFILE_NAME
                : profileName;
        ProfileSettings profile = profileSettingsRepo
                .findByUser_IdAndNameIgnoreCase(userId, selectedProfile)
                .orElseThrow(() -> new IllegalArgumentException("Profile not found: " + selectedProfile));

        profile.getMcps().stream()
                .filter(Mcp::isEnabled)
                .forEach(mcp -> {
                    if (!mcpPool.isLoaded(email, mcp.getName(), mcp.getType())) {
                        load(profile, mcp);
                    }
                });

        return mcpPool.getTools(email, profile.getMcps().stream()
                .filter(Mcp::isEnabled)
                .toList());
    }

    @Transactional(readOnly = true)
    public void checkActiveMcps() {
        profileSettingsRepo.findAll().forEach(profile -> profile.getMcps().stream()
                .filter(Mcp::isEnabled)
                .filter(mcp -> mcpPool.isLoaded(profile.getUser().getEmail(), mcp.getName(), mcp.getType()))
                .forEach(mcp -> check(profile, mcp)));
    }

    @Transactional(readOnly = true)
    public void refreshActiveTools() {
        profileSettingsRepo.findAll().forEach(profile -> profile.getMcps().stream()
                .filter(Mcp::isEnabled)
                .filter(mcp -> mcpPool.isLoaded(profile.getUser().getEmail(), mcp.getName(), mcp.getType()))
                .forEach(mcp -> mcpPool.refreshTools(
                        profile.getUser().getEmail(), mcp.getName(), mcp.getType())));
    }

    public void retryFailedMcps() {
        failedMcps.forEach((key, mcp) -> {
            Instant nextRetry = retryAfter.get(key);
            if (nextRetry != null && Instant.now().isBefore(nextRetry)) {
                return;
            }
            String user = failedUsers.get(key);
            try {
                mcpPool.loadPersistedMcp(user, mcp);
                markReady(user, mcp);
                failedMcps.remove(key);
                failedUsers.remove(key);
                retryAttempts.remove(key);
                retryAfter.remove(key);
            } catch (Exception exception) {
                scheduleRetry(key, user, mcp, exception);
            }
        });
    }

    public void start(String email, String mcpName) {
        Mcp mcp = findMcp(email, mcpName);
        if (!mcp.isEnabled()) {
            throw new IllegalArgumentException("MCP is disabled: " + mcpName);
        }
        markStarting(email, mcp);
        try {
            mcpPool.loadPersistedMcp(email, mcp);
            markReady(email, mcp);
        } catch (RuntimeException exception) {
            markFailed(email, mcp, exception);
            throw exception;
        }
    }

    public void stop(String email, String mcpName) {
        Mcp mcp = findMcp(email, mcpName);
        mcpPool.stop(email, mcpName, mcp.getType());
        markStopped(email, mcp);
    }

    public void restart(String email, String mcpName) {
        stop(email, mcpName);
        start(email, mcpName);
    }

    public void reload(String email, String mcpName) {
        restart(email, mcpName);
    }

    @Transactional
    public void setEnabled(String email, String mcpName, boolean enabled) {
        Mcp mcp = findMcp(email, mcpName);
        mcp.setEnabled(enabled);
        if (!enabled) {
            mcpPool.stop(email, mcpName, mcp.getType());
            markStopped(email, mcp);
        }
    }

    @Transactional
    public void setLoadPolicy(String email, String mcpName, McpLoadPolicy policy) {
        Mcp mcp = findMcp(email, mcpName);
        mcp.setLoadPolicy(policy);
        if (policy == McpLoadPolicy.EAGER && mcp.isEnabled()) {
            start(email, mcpName);
        }
    }

    public List<McpStatusDto> getStatuses(String email) {
        return statuses.entrySet().stream()
                .filter(entry -> entry.getKey().startsWith(email + ":"))
                .map(Map.Entry::getValue)
                .toList();
    }

    private void load(ProfileSettings profile, Mcp mcp) {
        String user = profile.getUser().getEmail();
        try {
            markStarting(user, mcp);
            mcpPool.loadPersistedMcp(user, mcp);
            markReady(user, mcp);
            failedMcps.remove(runtimeKey(user, mcp));
            failedUsers.remove(runtimeKey(user, mcp));
        } catch (Exception exception) {
            failedMcps.put(runtimeKey(user, mcp), mcp);
            failedUsers.put(runtimeKey(user, mcp), user);
            markFailed(user, mcp, exception);
            log.warn("Unable to load MCP '{}' for user '{}': {}", mcp.getName(), user, exception.getMessage());
        }
    }

    private void check(ProfileSettings profile, Mcp mcp) {
        String user = profile.getUser().getEmail();
        if (mcpPool.checkHealth(user, mcp.getName(), mcp.getType())) {
            markReady(user, mcp);
            retryAttempts.remove(runtimeKey(user, mcp));
            retryAfter.remove(runtimeKey(user, mcp));
            return;
        }

        markFailed(user, mcp, new IllegalStateException("MCP health check failed"));
        if (!mcp.isRestartOnFailure()) {
            return;
        }

        String key = runtimeKey(user, mcp);
        Instant nextRetry = retryAfter.get(key);
        if (nextRetry != null && Instant.now().isBefore(nextRetry)) {
            return;
        }
        try {
            mcpPool.restart(user, mcp.getName(), mcp.getType());
            markReady(user, mcp);
            retryAttempts.remove(key);
            retryAfter.remove(key);
        } catch (Exception exception) {
            scheduleRetry(key, user, mcp, exception);
        }
    }

    private void scheduleRetry(String key, String user, Mcp mcp, Exception exception) {
        int attempt = retryAttempts.merge(key, 1, Integer::sum);
        long delaySeconds = Math.min(300, 5L << Math.min(attempt - 1, 6));
        retryAfter.put(key, Instant.now().plus(Duration.ofSeconds(delaySeconds)));
        markFailed(user, mcp, exception);
        log.warn("Unable to recover MCP '{}' for user '{}': {}", mcp.getName(), user, exception.getMessage());
    }

    private Mcp findMcp(String email, String name) {
        Long userId = userRepo.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("User not found: " + email))
                .getId();
        return profileSettingsRepo.findAllByUser_Id(userId).stream()
                .flatMap(profile -> profile.getMcps().stream())
                .filter(mcp -> name.equals(mcp.getName()))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("MCP not found: " + name));
    }

    private String runtimeKey(String user, Mcp mcp) {
        return user + ":" + mcp.getId();
    }

    private void markStarting(String user, Mcp mcp) {
        putStatus(user, mcp, McpRuntimeStatus.STARTING, null);
    }

    private void markReady(String user, Mcp mcp) {
        putStatus(user, mcp, McpRuntimeStatus.READY, null);
    }

    private void markStopped(String user, Mcp mcp) {
        putStatus(user, mcp, McpRuntimeStatus.STOPPED, null);
    }

    private void markFailed(String user, Mcp mcp, Exception exception) {
        putStatus(user, mcp, McpRuntimeStatus.FAILED, exception.getMessage());
    }

    private void putStatus(String user, Mcp mcp, McpRuntimeStatus status, String error) {
        statuses.put(runtimeKey(user, mcp), new McpStatusDto(
                mcp.getId(), mcp.getName(), status, Instant.now(), error));
    }
}
