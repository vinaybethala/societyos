package com.societyos.service;

import com.societyos.dto.response.UserResponse;
import com.societyos.entity.Role;
import com.societyos.entity.User;
import com.societyos.entity.enums.RoleType;
import com.societyos.entity.enums.UserStatus;
import com.societyos.exception.ResourceNotFoundException;
import com.societyos.repository.UserRepository;
import com.societyos.service.impl.UserServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private UserServiceImpl userService;

    private User testUser;

    @BeforeEach
    void setUp() {
        Role role = new Role(RoleType.ROLE_RESIDENT, "Resident");
        testUser = new User("user1", "user1@societyos.com", "hash", "User One",
                "+919876543210", UserStatus.ACTIVE, Set.of(role));
        testUser.setId(1L);
    }

    @Test
    @DisplayName("Should return user by ID")
    void shouldGetUserById() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(testUser));

        UserResponse res = userService.getUserById(1L);

        assertThat(res.username()).isEqualTo("user1");
        assertThat(res.roles()).contains("ROLE_RESIDENT");
    }

    @Test
    @DisplayName("Should throw ResourceNotFoundException when user ID not found")
    void shouldThrowWhenUserNotFound() {
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.getUserById(99L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("Should filter users by role or return all paginated")
    void shouldListUsersWithAndWithoutRoleFilter() {
        Pageable pageable = PageRequest.of(0, 10);
        Page<User> page = new PageImpl<>(List.of(testUser));

        when(userRepository.findByRoles_Name(RoleType.ROLE_RESIDENT, pageable)).thenReturn(page);
        when(userRepository.findAll(pageable)).thenReturn(page);

        assertThat(userService.getAllUsers(RoleType.ROLE_RESIDENT, pageable).getContent()).hasSize(1);
        assertThat(userService.getAllUsers(null, pageable).getContent()).hasSize(1);
    }
}
