package com.example.harnness.Controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import com.example.harnness.User.UserService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/users")
@RequiredArgsConstructor
public class SystemController {

    private final UserService userService;

    @GetMapping("/{id}/notifications/subscribe")
    public SseEmitter subscribeToNotifications(@PathVariable Long id) {
        return userService.subscribeToNotifications(id);
    }

    @PostMapping("/{id}/notifications/{notificationId}/solve")
    public ResponseEntity<Void> solveNotification(
            @PathVariable Long id,
            @PathVariable Long notificationId,
            @RequestParam(required = false) String solution) {
        userService.solveNotification(id, notificationId, solution);
        return ResponseEntity.noContent().build();
    }
}
