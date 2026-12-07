package com.societyos.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.societyos.dto.request.*;
import com.societyos.dto.response.BlockResponse;
import com.societyos.dto.response.FlatResponse;
import com.societyos.dto.response.VisitorResponse;
import com.societyos.entity.Role;
import com.societyos.entity.User;
import com.societyos.entity.enums.*;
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
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Set;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class VisitorControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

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
    private String securityToken;
    private User residentUser;

    @BeforeEach
    void setUp() {
        Role adminRole = roleRepository.findByName(RoleType.ROLE_ADMIN).orElseGet(() ->
                roleRepository.save(new Role(RoleType.ROLE_ADMIN, "Admin")));
        Role residentRole = roleRepository.findByName(RoleType.ROLE_RESIDENT).orElseGet(() ->
                roleRepository.save(new Role(RoleType.ROLE_RESIDENT, "Resident")));
        Role securityRole = roleRepository.findByName(RoleType.ROLE_SECURITY).orElseGet(() ->
                roleRepository.save(new Role(RoleType.ROLE_SECURITY, "Security")));

        long suffix = System.nanoTime();

        User admin = User.builder()
                .username("admin_vis_" + suffix)
                .email("admin_vis_" + suffix + "@societyos.com")
                .passwordHash(passwordEncoder.encode("AdminPass"))
                .fullName("Visitor Admin")
                .status(UserStatus.ACTIVE)
                .roles(Set.of(adminRole))
                .build();
        admin = userRepository.save(admin);
        adminToken = jwtService.generateToken(UserPrincipal.create(admin));

        residentUser = User.builder()
                .username("res_vis_" + suffix)
                .email("res_vis_" + suffix + "@societyos.com")
                .passwordHash(passwordEncoder.encode("ResPass"))
                .fullName("Visitor Resident")
                .status(UserStatus.ACTIVE)
                .roles(Set.of(residentRole))
                .build();
        residentUser = userRepository.save(residentUser);
        residentToken = jwtService.generateToken(UserPrincipal.create(residentUser));

        User security = User.builder()
                .username("sec_vis_" + suffix)
                .email("sec_vis_" + suffix + "@societyos.com")
                .passwordHash(passwordEncoder.encode("SecPass"))
                .fullName("Main Gate Security")
                .status(UserStatus.ACTIVE)
                .roles(Set.of(securityRole))
                .build();
        security = userRepository.save(security);
        securityToken = jwtService.generateToken(UserPrincipal.create(security));
    }

    @Test
    @DisplayName("Complete Visitor Flows: pre-approved gate pass + wrong-flat/reuse rejection + walk-in approval + filtered log")
    void shouldExecuteVisitorManagementFlows() throws Exception {
        long suffix = System.nanoTime();

        // 1. Setup Block, two Flats (flatId and wrongFlatId), and assign resident to flatId
        MvcResult blockRes = mockMvc.perform(post("/api/v1/blocks")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateBlockRequest("VisTower_" + suffix, "Desc", 5))))
                .andExpect(status().isCreated())
                .andReturn();
        Long blockId = objectMapper.readValue(blockRes.getResponse().getContentAsString(), BlockResponse.class).id();

        MvcResult flat1Res = mockMvc.perform(post("/api/v1/flats")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateFlatRequest(blockId, "V-101", 1, FlatType.TWO_BHK))))
                .andExpect(status().isCreated())
                .andReturn();
        Long flatId = objectMapper.readValue(flat1Res.getResponse().getContentAsString(), FlatResponse.class).id();

        MvcResult flat2Res = mockMvc.perform(post("/api/v1/flats")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateFlatRequest(blockId, "V-102", 1, FlatType.TWO_BHK))))
                .andExpect(status().isCreated())
                .andReturn();
        Long wrongFlatId = objectMapper.readValue(flat2Res.getResponse().getContentAsString(), FlatResponse.class).id();

        mockMvc.perform(post("/api/v1/residents/assign")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new AssignResidentRequest(residentUser.getId(), flatId, ResidentType.OWNER, LocalDate.now(), true))))
                .andExpect(status().isCreated());

        // 2. Resident pre-approves visitor
        PreApproveVisitorRequest preApproveReq = new PreApproveVisitorRequest(
                flatId, "Suresh Kumar", "+919811122233", VisitorType.GUEST,
                LocalDateTime.now().minusMinutes(5), LocalDateTime.now().plusHours(4), "Friend visit");

        MvcResult preRes = mockMvc.perform(post("/api/v1/visitors/pre-approve")
                        .header("Authorization", "Bearer " + residentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(preApproveReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status", is("PRE_APPROVED")))
                .andExpect(jsonPath("$.passCode", startsWith("VIS-")))
                .andReturn();
        VisitorResponse preApproved = objectMapper.readValue(preRes.getResponse().getContentAsString(), VisitorResponse.class);

        // 3. RBAC: Resident cannot perform gate check-in -> 403 Forbidden
        mockMvc.perform(post("/api/v1/visitors/verify-and-checkin")
                        .header("Authorization", "Bearer " + residentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new VerifyCheckInRequest(preApproved.passCode(), flatId, null))))
                .andExpect(status().isForbidden());

        // 4. Security tries wrong flat -> 400 Bad Request
        mockMvc.perform(post("/api/v1/visitors/verify-and-checkin")
                        .header("Authorization", "Bearer " + securityToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new VerifyCheckInRequest(preApproved.passCode(), wrongFlatId, null))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("not valid for the specified flat")));

        // 5. Security verifies pass for correct flat -> CHECKED_IN
        mockMvc.perform(post("/api/v1/visitors/verify-and-checkin")
                        .header("Authorization", "Bearer " + securityToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new VerifyCheckInRequest(preApproved.passCode(), flatId, "ID verified"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("CHECKED_IN")))
                .andExpect(jsonPath("$.checkInTime", notNullValue()));

        // 6. Security tries to reuse the already used pass -> 400 Bad Request
        mockMvc.perform(post("/api/v1/visitors/verify-and-checkin")
                        .header("Authorization", "Bearer " + securityToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new VerifyCheckInRequest(preApproved.passCode(), flatId, null))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("already been used")));

        // 7. Security checks out visitor -> CHECKED_OUT
        mockMvc.perform(patch("/api/v1/visitors/" + preApproved.id() + "/check-out")
                        .header("Authorization", "Bearer " + securityToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("CHECKED_OUT")))
                .andExpect(jsonPath("$.checkOutTime", notNullValue()));

        // 8. Walk-in visitor flow: Security logs walk-in -> Resident approves -> Security checks in
        MvcResult walkInRes = mockMvc.perform(post("/api/v1/visitors/walk-in")
                        .header("Authorization", "Bearer " + securityToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new WalkInVisitorRequest(
                                flatId, "Swiggy Driver", "+919822233344", VisitorType.DELIVERY, "Food delivery"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status", is("PENDING_APPROVAL")))
                .andReturn();
        VisitorResponse walkIn = objectMapper.readValue(walkInRes.getResponse().getContentAsString(), VisitorResponse.class);

        mockMvc.perform(patch("/api/v1/visitors/" + walkIn.id() + "/decision")
                        .header("Authorization", "Bearer " + residentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new VisitorDecisionRequest(true, 1, "Send up"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("PRE_APPROVED")));

        mockMvc.perform(post("/api/v1/visitors/verify-and-checkin")
                        .header("Authorization", "Bearer " + securityToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new VerifyCheckInRequest(walkIn.passCode(), flatId, "Delivered"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("CHECKED_IN")));

        // 9. Filtered & paginated visitor log
        mockMvc.perform(get("/api/v1/visitors")
                        .header("Authorization", "Bearer " + securityToken)
                        .param("flatId", flatId.toString())
                        .param("visitorType", "DELIVERY"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].visitorName", is("Swiggy Driver")));

        mockMvc.perform(get("/api/v1/visitors/my-visitors")
                        .header("Authorization", "Bearer " + residentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)));
    }
}
