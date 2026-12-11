package com.example.harnness.User;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.example.harnness.Tools.Mcp.McpPool;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepo userRepo;

    @Mock
    private McpPool mcpPool;

    @Mock
    private com.example.harnness.ProfileSettings.ProfileSettingsRepo profileSettingsRepo;

    @InjectMocks
    private UserService userService;

    @Test
    void createSynchronizesUserWithMcpPool() {
        User user = user("alice@example.com");
        when(userRepo.save(user)).thenReturn(user);

        userService.create(user);

        verify(mcpPool).createUser("alice@example.com");
    }

    @Test
    void deleteRemovesUserFromMcpPool() {
        User user = user("alice@example.com");
        when(userRepo.findById(1L)).thenReturn(java.util.Optional.of(user));
        when(mcpPool.containsUser("alice@example.com")).thenReturn(true);

        userService.delete(1L);

        verify(userRepo).delete(user);
        verify(mcpPool).deleteUser("alice@example.com");
    }

    @Test
    void findIdByEmailReturnsUserId() {
        User user = user("alice@example.com");
        user.setId(42L);
        when(userRepo.findByEmail("alice@example.com"))
                .thenReturn(java.util.Optional.of(user));

        Long userId = userService.findIdByEmail("alice@example.com");

        org.junit.jupiter.api.Assertions.assertEquals(42L, userId);
    }

    @Test
    void updateRenamesMcpUserWhenEmailChanges() {
        User existing = user("old@example.com");
        User input = user("new@example.com");
        when(userRepo.findById(1L)).thenReturn(java.util.Optional.of(existing));
        when(userRepo.save(existing)).thenReturn(existing);

        userService.update(1L, input);

        verify(mcpPool).renameUser("old@example.com", "new@example.com");
    }

    private User user(String email) {
        User user = new User();
        user.setEmail(email);
        return user;
    }
}
