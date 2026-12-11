package com.example.harnness.User;

import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;

@Component
@Profile("dev")
@RequiredArgsConstructor
public class DevUserSeeder implements ApplicationRunner {

    private static final String TEST_USER_EMAIL = "test@example.com";

    private final UserRepo userRepo;
    private final UserService userService;

    @Override
    public void run(org.springframework.boot.ApplicationArguments args) {
        if (userRepo.findByEmail(TEST_USER_EMAIL).isPresent()) {
            return;
        }

        User user = new User();
        user.setEmail(TEST_USER_EMAIL);
        userService.create(user);
    }
}
