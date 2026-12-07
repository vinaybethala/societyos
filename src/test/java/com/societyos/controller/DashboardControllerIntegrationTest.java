package com.societyos.controller;

import com.societyos.entity.Role;
import com.societyos.entity.User;
import com.societyos.entity.enums.RoleType;
import com.societyos.entity.enums.UserStatus;
import com.societyos.repository.RoleRepository;
import com.societyos.repository.UserRepository;
import com.societyos.security.JwtService;
import com.societyos.security.UserPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Set;

import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class DashboardControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    private String adminToken;
    private String residentToken;

    @BeforeEach
    void setUp() {
        Role adminRole = roleRepository.findByName(RoleType.ROLE_ADMIN).orElseGet(() ->
                roleRepository.save(new Role(RoleType.ROLE_ADMIN, "Admin")));
        Role residentRole = roleRepository.findByName(RoleType.ROLE_RESIDENT).orElseGet(() ->
                roleRepository.save(new Role(RoleType.ROLE_RESIDENT, "Resident")));

        long suffix = System.nanoTime();

        User admin = User.builder()
                .username("admin_dash_" + suffix)
                .email("admin_dash_" + suffix + "@societyos.com")
                .passwordHash(passwordEncoder.encode("AdminPass"))
                .fullName("Dash Admin")
                .status(UserStatus.ACTIVE)
                .roles(Set.of(adminRole))
                .build();
        adminToken = jwtService.generateToken(UserPrincipal.create(userRepository.save(admin)));

        User resident = User.builder()
                .username("res_dash_" + suffix)
                .email("res_dash_" + suffix + "@societyos.com")
                .passwordHash(passwordEncoder.encode("ResPass"))
                .fullName("Dash Resident")
                .status(UserStatus.ACTIVE)
                .roles(Set.of(residentRole))
                .build();
        residentToken = jwtService.generateToken(UserPrincipal.create(userRepository.save(resident)));
    }

    @Test
    @DisplayName("GET /api/v1/dashboard/admin should return 200 for ADMIN and 403 for RESIDENT")
    void shouldEnforceAdminDashboardRbacAndReturnMetrics() throws Exception {
        mockMvc.perform(get("/api/v1/dashboard/admin")
                        .header("Authorization", "Bearer " + residentToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/dashboard/admin")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pendingComplaints", notNullValue()))
                .andExpect(jsonPath("$.slaBreachedComplaints", notNullValue()))
                .andExpect(jsonPath("$.currentBillingMonth", notNullValue()))
                .andExpect(jsonPath("$.openVisitors", notNullValue()));
    }

    @Test
    @DisplayName("GET /api/v1/dashboard/resident should return 200 for RESIDENT and 403 for ADMIN")
    void shouldEnforceResidentDashboardRbacAndReturnMetrics() throws Exception {
        mockMvc.perform(get("/api/v1/dashboard/resident")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/dashboard/resident")
                        .header("Authorization", "Bearer " + residentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeFlatsCount", notNullValue()))
                .andExpect(jsonPath("$.totalDueAmount", notNullValue()))
                .andExpect(jsonPath("$.myOpenComplaintsCount", notNullValue()));
    }
}
