package com.example.harnness.Tools.Mcp.McpStorage;

import com.example.harnness.ProfileSettings.ProfileSettings;
import com.example.harnness.ProfileSettings.ProfileSettingsRepo;
import com.example.harnness.Tools.Mcp.Contracts.RemoteMcpInputDto;
import com.example.harnness.Tools.Mcp.McpStorage.Tools.McpTool;
import com.example.harnness.Tools.Mcp.McpStorage.Tools.McpToolService;
import com.example.harnness.Tools.Mcp.McpStorage.enums.McpEnvironment;
import com.example.harnness.Tools.Mcp.McpStorage.enums.McpLoadPolicy;
import com.example.harnness.Tools.Mcp.McpToolNameParser;
import com.example.harnness.User.User;
import com.example.harnness.User.UserRepo;
import com.example.harnness.User.UserService;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service("profileMcpService")
@RequiredArgsConstructor
public class McpService {

    private final McpRepo mcpRepo;
    private final ProfileSettingsRepo profileSettingsRepo;
    private final UserRepo userRepo;
    private final McpToolService mcpToolService;

    @Transactional
    public void registerDefault(String email, com.example.harnness.Tools.Mcp.Contracts.McpInputDto input) {
        User user = userRepo.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found: " + email));
        ProfileSettings profile = profileSettingsRepo
                .findByUser_IdAndNameIgnoreCase(user.getId(), UserService.DEFAULT_PROFILE_NAME)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Default profile not found"));

        Map<String, Object> arguments = new HashMap<>();
        arguments.put("builder", input.getBuilder());
        arguments.put("args", input.getArgs());
        if (input.getEnv() != null && !input.getEnv().isEmpty()) arguments.put("env", input.getEnv());

        Mcp existing = profile.getMcps().stream()
                .filter(mcp -> input.getName().equals(mcp.getName()))
                .findFirst()
                .orElse(null);
        if (existing != null) {
            existing.setType("local");
            existing.setArguments(arguments);
            existing.setEnvironment(McpEnvironment.LOCAL);
            mcpRepo.save(existing);
            return;
        }

        Mcp mcp = new Mcp();
        mcp.setName(input.getName());
        mcp.setType("local");
        mcp.setArguments(arguments);
        mcp.setEnvironment(McpEnvironment.LOCAL);
        profile.getMcps().add(mcp);
        profileSettingsRepo.save(profile);
    }

    @Transactional
    public void ensureDefaultSearxng(String email, String builder, String args, String url) {
        User user = userRepo.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found: " + email));
        ProfileSettings profile = profileSettingsRepo
                .findByUser_IdAndNameIgnoreCase(user.getId(), UserService.DEFAULT_PROFILE_NAME)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Default profile not found"));
        Map<String, Object> arguments = new HashMap<>();
        arguments.put("builder", builder);
        arguments.put("args", args);
        arguments.put("env", Map.of("SEARXNG_URL", url));
        Mcp mcp = profile.getMcps().stream()
                .filter(candidate -> "searxng".equalsIgnoreCase(candidate.getName()))
                .findFirst()
                .orElseGet(() -> {
                    Mcp created = new Mcp();
                    created.setName("searxng");
                    profile.getMcps().add(created);
                    return created;
                });
        mcp.setType("local");
        mcp.setArguments(arguments);
        mcp.setLoadPolicy(McpLoadPolicy.EAGER);
        mcp.setEnabled(true);
        mcp.setEnvironment(McpEnvironment.LOCAL);
        profileSettingsRepo.save(profile);
    }

    @Transactional
    public int removeDefaultSearxng() {
        int removed = 0;
        for (ProfileSettings profile : profileSettingsRepo.findAll()) {
            boolean changed = profile.getMcps().removeIf(mcp -> "searxng".equalsIgnoreCase(mcp.getName()));
            if (changed) {
                removed++;
                profileSettingsRepo.save(profile);
            }
        }
        return removed;
    }

    @Transactional
    public void registerDefaultRemote(String email, RemoteMcpInputDto input) {
        User user = userRepo.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found: " + email));
        ProfileSettings profile = profileSettingsRepo
                .findByUser_IdAndNameIgnoreCase(user.getId(), UserService.DEFAULT_PROFILE_NAME)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Default profile not found"));

        Map<String, Object> arguments = new HashMap<>();
        arguments.put("url", input.getUrl());
        arguments.put("transport", input.getTransport().name());
        arguments.put("headers", input.getHeaders());

        Mcp existing = profile.getMcps().stream()
                .filter(mcp -> input.getName().equals(mcp.getName()))
                .findFirst()
                .orElse(null);
        if (existing != null) {
            existing.setType("remote");
            existing.setArguments(arguments);
            existing.setEnvironment(McpEnvironment.RESTRICTED);
            mcpRepo.save(existing);
            return;
        }

        Mcp mcp = new Mcp();
        mcp.setName(input.getName());
        mcp.setType("remote");
        mcp.setArguments(arguments);
        mcp.setEnvironment(McpEnvironment.RESTRICTED);
        profile.getMcps().add(mcp);
        profileSettingsRepo.save(profile);
    }

    @Transactional
    public void assignToProfile(String email, String profileName, String mcpName) {
        User user = userRepo.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found: " + email));
        ProfileSettings defaultProfile = profileSettingsRepo
                .findByUser_IdAndNameIgnoreCase(user.getId(), UserService.DEFAULT_PROFILE_NAME)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Default profile not found"));
        ProfileSettings targetProfile = profileSettingsRepo
                .findByUser_IdAndNameIgnoreCase(user.getId(), profileName)
                .orElseThrow(
                        () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Profile not found: " + profileName));
        Mcp mcp = defaultProfile.getMcps().stream()
                .filter(candidate -> mcpName.equals(candidate.getName()))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "MCP not found: " + mcpName));

        if (targetProfile.getMcps().stream().noneMatch(candidate -> mcp.getId().equals(candidate.getId()))) {
            targetProfile.getMcps().add(mcp);
            profileSettingsRepo.save(targetProfile);
        }
    }

    @Transactional
    public void assignToProfile(Long userId, Long targetProfileId, Long mcpId) {
        ProfileSettings targetProfile = findProfileSettings(userId, targetProfileId);
        ProfileSettings defaultProfile = profileSettingsRepo
                .findByUser_IdAndNameIgnoreCase(userId, UserService.DEFAULT_PROFILE_NAME)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Default profile not found"));
        Mcp mcp = defaultProfile.getMcps().stream()
                .filter(candidate -> mcpId.equals(candidate.getId()))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "MCP not found in default profile: " + mcpId));
        if (targetProfile.getMcps().stream().noneMatch(candidate -> mcpId.equals(candidate.getId()))) {
            targetProfile.getMcps().add(mcp);
            profileSettingsRepo.save(targetProfile);
        }
    }

    @Transactional
    public void synchronizeTools(String email, String mcpName, Collection<String> toolNames) {
        User user = userRepo.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found: " + email));
        Mcp mcp = profileSettingsRepo.findAllByUser_Id(user.getId()).stream()
                .flatMap(profile -> profile.getMcps().stream())
                .filter(candidate -> mcpName.equals(candidate.getName()))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "MCP not found: " + mcpName));
        mcpToolService.synchronize(mcp, toolNames);
    }

    @Transactional
    public Mcp create(Long userId, Long profileSettingsId, Mcp mcp) {
        ProfileSettings profileSettings = findProfileSettings(userId, profileSettingsId);
        profileSettings.getMcps().add(mcp);
        profileSettingsRepo.save(profileSettings);
        return mcp;
    }

    @Transactional(readOnly = true)
    public List<Mcp> findAll(Long userId, Long profileSettingsId) {
        ProfileSettings profileSettings = findProfileSettings(userId, profileSettingsId);
        profileSettings.getMcps().size();
        return profileSettings.getMcps();
    }

    @Transactional(readOnly = true)
    public List<McpTool> findTools(Long userId, Long profileSettingsId, Long mcpId) {
        findById(userId, profileSettingsId, mcpId);
        return mcpToolService.findAll(mcpId);
    }

    @Transactional(readOnly = true)
    public Mcp findById(Long userId, Long profileSettingsId, Long id) {
        return findProfileSettings(userId, profileSettingsId).getMcps().stream()
                .filter(mcp -> id.equals(mcp.getId()))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "MCP not found: " + id));
    }

    @Transactional(readOnly = true)
    public Mcp findByName(Long userId, Long profileSettingsId, String name) {
        return findProfileSettings(userId, profileSettingsId).getMcps().stream()
                .filter(mcp -> name != null
                        && (name.equals(mcp.getName())
                                || McpToolNameParser.providerSafe(mcp.getName()).equals(name)))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "MCP not found: " + name));
    }

    @Transactional
    public Mcp update(Long userId, Long profileSettingsId, Long id, Mcp input) {
        Mcp existing = findById(userId, profileSettingsId, id);
        existing.setName(input.getName());
        existing.setType(input.getType());
        existing.setArguments(input.getArguments());
        existing.setLoadPolicy(input.getLoadPolicy());
        existing.setEnabled(input.isEnabled());
        existing.setRestartOnFailure(input.isRestartOnFailure());
        existing.setEnvironment(input.getEnvironment());
        return mcpRepo.save(existing);
    }

    @Transactional
    public void delete(Long userId, Long profileSettingsId, Long id) {
        ProfileSettings profileSettings = findProfileSettings(userId, profileSettingsId);
        profileSettings.getMcps().remove(findById(userId, profileSettingsId, id));
        profileSettingsRepo.save(profileSettings);
    }

    private ProfileSettings findProfileSettings(Long userId, Long profileSettingsId) {
        return profileSettingsRepo
                .findByIdAndUser_Id(profileSettingsId, userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Profile settings not found: " + profileSettingsId));
    }
}
