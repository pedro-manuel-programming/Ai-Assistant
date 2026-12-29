package com.example.harnness.User;

import com.example.harnness.ProfileSettings.ProfileSettings;
import com.example.harnness.ProfileSettings.ProfileSettingsRepo;
import com.example.harnness.Tools.Mcp.McpPool;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@Service
@RequiredArgsConstructor
@Slf4j
public class UserService {

    public static final String DEFAULT_PROFILE_NAME = "default";

    private final UserRepo userRepo;
    private final McpPool mcpPool;
    private final ProfileSettingsRepo profileSettingsRepo;
    private final NotificationPool notificationPool;
    private final Map<Long, List<SseEmitter>> notificationSubscribers = new ConcurrentHashMap<>();

    @Transactional
    public User create(User user) {
        User saved = userRepo.save(user);
        mcpPool.createUser(saved.getEmail());
        ensureDefaultProfile(saved);
        return saved;
    }

    private void ensureDefaultProfile(User user) {
        if (profileSettingsRepo
                .findByUser_IdAndNameIgnoreCase(user.getId(), DEFAULT_PROFILE_NAME)
                .isEmpty()) {
            ProfileSettings profileSettings = new ProfileSettings();
            profileSettings.setName(DEFAULT_PROFILE_NAME);
            profileSettings.setDescription("Default profile");
            profileSettings.setUser(user);
            profileSettingsRepo.save(profileSettings);
        }
    }

    @Transactional(readOnly = true)
    public List<User> findAll() {
        return userRepo.findAll();
    }

    @Transactional(readOnly = true)
    public User findById(Long id) {
        return userRepo.findById(id).orElseThrow(() -> notFound(id));
    }

    @Transactional(readOnly = true)
    public Long findIdByEmail(String email) {
        return userRepo.findByEmail(email)
                .map(User::getId)
                .orElseThrow(
                        () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found with email: " + email));
    }

    public SseEmitter subscribeToNotifications(Long userId) {
        findById(userId);

        SseEmitter emitter = new SseEmitter(0L);
        List<SseEmitter> subscribers =
                notificationSubscribers.computeIfAbsent(userId, ignored -> new CopyOnWriteArrayList<>());
        subscribers.add(emitter);
        log.info("Notification SSE subscriber connected: userId={}, subscribers={}", userId, subscribers.size());
        try {
            emitter.send(SseEmitter.event().name("notification-ready").data("connected"));
        } catch (Exception exception) {
            removeSubscriber(userId, emitter);
            throw new IllegalStateException("Unable to initialize notification stream", exception);
        }

        Runnable cleanup = () -> removeSubscriber(userId, emitter);
        emitter.onCompletion(cleanup);
        emitter.onTimeout(cleanup);
        emitter.onError(ignored -> cleanup.run());
        return emitter;
    }

    public Long sendNotification(Long userId, String message) {
        findById(userId);
        if (message == null || message.isBlank()) {
            throw new IllegalArgumentException("Notification message cannot be blank");
        }

        Long notificationId = notificationPool.registerNotification(userId, message);

        List<SseEmitter> subscribers = notificationSubscribers.get(userId);
        if (subscribers == null) {
            return notificationId;
        }

        for (SseEmitter emitter : subscribers) {
            try {
                Map<String, Object> event = new java.util.HashMap<>();
                event.put("notificationId", notificationId);
                event.put("message", message);
                if (message.contains("question-options")) {
                    event.put(
                            "options",
                            List.of(
                                    Map.of(
                                            "label",
                                            "Allow",
                                            "method",
                                            "POST",
                                            "url",
                                            "/users/" + userId + "/notifications/" + notificationId
                                                    + "/solve?solution=allow"),
                                    Map.of(
                                            "label",
                                            "Deny",
                                            "method",
                                            "POST",
                                            "url",
                                            "/users/" + userId + "/notifications/" + notificationId
                                                    + "/solve?solution=deny")));
                }
                emitter.send(SseEmitter.event().name("notification").data(event));
            } catch (Exception exception) {
                removeSubscriber(userId, emitter);
            }
        }
        return notificationId;
    }

    public void publishProgress(Long userId, int percent, String message) {
        if (userId == null) return;
        List<SseEmitter> subscribers = notificationSubscribers.get(userId);
        log.info(
                "Publishing notification progress: userId={}, percent={}, subscribers={}",
                userId,
                percent,
                subscribers == null ? 0 : subscribers.size());
        if (subscribers == null) return;
        Map<String, Object> event =
                Map.of("notificationId", -userId, "message", message, "progress", true, "progressPercent", percent);
        for (SseEmitter emitter : subscribers) {
            try {
                emitter.send(SseEmitter.event().name("notification").data(event));
            } catch (Exception exception) {
                removeSubscriber(userId, emitter);
            }
        }
    }

    public void solveNotification(Long userId, Long notificationId, String solution) {
        findById(userId);
        notificationPool.solveNotification(userId, notificationId, solution);
    }

    public String waitForNotification(Long userId, Long notificationId) {
        findById(userId);
        return notificationPool.waitForNotification(userId, notificationId);
    }

    private void removeSubscriber(Long userId, SseEmitter emitter) {
        List<SseEmitter> subscribers = notificationSubscribers.get(userId);
        if (subscribers == null) {
            return;
        }
        subscribers.remove(emitter);
        if (subscribers.isEmpty()) {
            notificationSubscribers.remove(userId, subscribers);
        }
    }

    @Transactional
    public User update(Long id, User input) {
        User existing = findById(id);
        String oldEmail = existing.getEmail();
        existing.setEmail(input.getEmail());
        User saved = userRepo.save(existing);

        if (!oldEmail.equals(saved.getEmail())) {
            mcpPool.renameUser(oldEmail, saved.getEmail());
        }
        return saved;
    }

    @Transactional
    public void delete(Long id) {
        User existing = findById(id);
        userRepo.delete(existing);
        if (mcpPool.containsUser(existing.getEmail())) {
            mcpPool.deleteUser(existing.getEmail());
        }
    }

    private ResponseStatusException notFound(Long id) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found: " + id);
    }
}
