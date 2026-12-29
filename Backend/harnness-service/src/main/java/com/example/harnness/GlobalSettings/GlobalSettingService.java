package com.example.harnness.GlobalSettings;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class GlobalSettingService {
    public static final String ROOT_NAME = "default";
    public static final String SEARCH_TOOL = "native_search_web";
    private static final int FAILURE_THRESHOLD = 3;
    private static final Duration ENGINE_COOLDOWN = Duration.ofMinutes(10);

    private final GlobalSettingRepo globalSettingRepo;
    private final GlobalToolConfigRepo toolConfigRepo;
    private final GlobalToolSettingRepo toolSettingRepo;

    @Transactional
    public synchronized GlobalToolConfig ensureSearchConfig() {
        GlobalToolConfig existing = toolConfigRepo
                .findByGlobalSetting_NameAndName(ROOT_NAME, SEARCH_TOOL)
                .orElse(null);
        if (existing != null) {
            ensureDefaults(existing);
            return existing;
        }

        GlobalSetting root = globalSettingRepo.findByName(ROOT_NAME).orElseGet(() -> {
            GlobalSetting setting = new GlobalSetting();
            setting.setName(ROOT_NAME);
            setting.setDescription("Application-wide tool configuration");
            return globalSettingRepo.save(setting);
        });
        GlobalToolConfig config = new GlobalToolConfig();
        config.setName(SEARCH_TOOL);
        config.setDescription("Global native web search configuration and engine health");
        config.setGlobalSetting(root);
        root.getToolConfigs().add(config);
        config = toolConfigRepo.save(config);
        ensureDefaults(config);
        return config;
    }

    @Transactional
    public SearchPolicy searchPolicy() {
        GlobalToolConfig config = ensureSearchConfig();
        return new SearchPolicy(
                Math.min(number(config, "maxResults", 100), 100),
                number(config, "crawlPercent", 70),
                number(config, "outputPercent", 90),
                number(config, "crawlRetries", 1));
    }

    @Transactional(readOnly = true)
    public Set<String> disabledEngines() {
        GlobalToolConfig config = toolConfigRepo
                .findByGlobalSetting_NameAndName(ROOT_NAME, SEARCH_TOOL)
                .orElse(null);
        if (config == null) return Set.of();
        Instant now = Instant.now();
        return toolSettingRepo
                .findAllByToolConfig_IdAndType(config.getId(), GlobalToolSettingType.ENGINE_HEALTH)
                .stream()
                .filter(setting -> instant(setting.getMetadata().get("disabledUntil"))
                        .map(until -> until.isAfter(now))
                        .orElse(false))
                .map(setting -> setting.getName().substring("engine.".length()))
                .collect(Collectors.toSet());
    }

    @Transactional
    public synchronized void recordEngineResults(Set<String> successful, Map<String, String> failed) {
        GlobalToolConfig config = ensureSearchConfig();
        Instant now = Instant.now();
        successful.stream()
                .filter(engine -> !failed.containsKey(engine))
                .forEach(engine -> saveHealth(config, engine, 0, null, now, null, null));
        failed.forEach((engine, reason) -> {
            GlobalToolSetting setting = toolSettingRepo
                    .findByToolConfig_IdAndName(config.getId(), "engine." + engine)
                    .orElse(null);
            int failures = setting == null ? 1 : integer(setting.getMetadata().get("failures")) + 1;
            Instant disabledUntil = failures >= FAILURE_THRESHOLD ? now.plus(ENGINE_COOLDOWN) : null;
            saveHealth(config, engine, failures, disabledUntil, null, now, reason);
        });
    }

    private void saveHealth(
            GlobalToolConfig config,
            String engine,
            int failures,
            Instant disabledUntil,
            Instant successAt,
            Instant failureAt,
            String reason) {
        String name = "engine." + engine;
        GlobalToolSetting setting = toolSettingRepo
                .findByToolConfig_IdAndName(config.getId(), name)
                .orElseGet(() -> {
                    GlobalToolSetting created = new GlobalToolSetting();
                    created.setName(name);
                    created.setType(GlobalToolSettingType.ENGINE_HEALTH);
                    created.setToolConfig(config);
                    config.getSettings().add(created);
                    return created;
                });
        Map<String, Object> metadata = new HashMap<>(setting.getMetadata());
        metadata.put("failures", failures);
        put(metadata, "disabledUntil", disabledUntil);
        put(metadata, "lastSuccessAt", successAt);
        put(metadata, "lastFailureAt", failureAt);
        put(metadata, "lastError", reason == null ? null : reason.substring(0, Math.min(reason.length(), 200)));
        setting.setValue(disabledUntil == null ? "available" : "disabled");
        setting.setMetadata(metadata);
        toolSettingRepo.save(setting);
    }

    private void ensureDefaults(GlobalToolConfig config) {
        ensure(config, "maxResults", "100", GlobalToolSettingType.NUMBER, "Maximum SearXNG results");
        ensure(config, "crawlPercent", "70", GlobalToolSettingType.NUMBER, "Percent of candidates crawled");
        ensure(config, "outputPercent", "90", GlobalToolSettingType.NUMBER, "Percent of requested results returned");
        ensure(config, "crawlRetries", "1", GlobalToolSettingType.NUMBER, "Retries after the first crawl attempt");
    }

    private void ensure(
            GlobalToolConfig config, String name, String value, GlobalToolSettingType type, String description) {
        if (toolSettingRepo.findByToolConfig_IdAndName(config.getId(), name).isPresent()) return;
        GlobalToolSetting setting = new GlobalToolSetting();
        setting.setName(name);
        setting.setValue(value);
        setting.setType(type);
        setting.setMetadata(new HashMap<>(Map.of("description", description)));
        setting.setToolConfig(config);
        config.getSettings().add(setting);
        toolSettingRepo.save(setting);
    }

    private int number(GlobalToolConfig config, String name, int fallback) {
        return toolSettingRepo
                .findByToolConfig_IdAndName(config.getId(), name)
                .map(GlobalToolSetting::getValue)
                .map(value -> {
                    try {
                        return Integer.parseInt(value);
                    } catch (RuntimeException ignored) {
                        return fallback;
                    }
                })
                .orElse(fallback);
    }

    private void put(Map<String, Object> metadata, String name, Object value) {
        if (value == null) metadata.remove(name);
        else metadata.put(name, value.toString());
    }

    private int integer(Object value) {
        if (value instanceof Number number) return number.intValue();
        try {
            return Integer.parseInt(String.valueOf(value));
        } catch (RuntimeException ignored) {
            return 0;
        }
    }

    private java.util.Optional<Instant> instant(Object value) {
        if (value == null) return java.util.Optional.empty();
        try {
            return java.util.Optional.of(Instant.parse(String.valueOf(value)));
        } catch (RuntimeException ignored) {
            return java.util.Optional.empty();
        }
    }

    public record SearchPolicy(int maxResults, int crawlPercent, int outputPercent, int crawlRetries) {}
}
