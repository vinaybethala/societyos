package com.societyos.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.societyos.dto.request.*;
import com.societyos.dto.response.*;
import com.societyos.entity.Complaint;
import com.societyos.entity.Role;
import com.societyos.entity.User;
import com.societyos.entity.enums.*;
import com.societyos.repository.ComplaintRepository;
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
class ComplaintControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private ComplaintRepository complaintRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    private String adminToken;
    private String residentToken;
    private User residentUser;

    @BeforeEach
    void setUp() {
        Role adminRole = roleRepository.findByName(RoleType.ROLE_ADMIN).orElseGet(() ->
                roleRepository.save(new Role(RoleType.ROLE_ADMIN, "Admin")));
        Role residentRole = roleRepository.findByName(RoleType.ROLE_RESIDENT).orElseGet(() ->
                roleRepository.save(new Role(RoleType.ROLE_RESIDENT, "Resident")));

        long suffix = System.nanoTime();

        User admin = User.builder()
                .username("admin_cmp_" + suffix)
                .email("admin_cmp_" + suffix + "@societyos.com")
                .passwordHash(passwordEncoder.encode("AdminPass"))
                .fullName("Complaint Admin")
                .status(UserStatus.ACTIVE)
                .roles(Set.of(adminRole))
                .build();
        admin = userRepository.save(admin);
        adminToken = jwtService.generateToken(UserPrincipal.create(admin));

        residentUser = User.builder()
                .username("res_cmp_" + suffix)
                .email("res_cmp_" + suffix + "@societyos.com")
                .passwordHash(passwordEncoder.encode("ResPass"))
                .fullName("Complaint Resident")
                .status(UserStatus.ACTIVE)
                .roles(Set.of(residentRole))
                .build();
        residentUser = userRepository.save(residentUser);
        residentToken = jwtService.generateToken(UserPrincipal.create(residentUser));
    }

    @Test
    @DisplayName("Complete Complaint Lifecycle: raise -> assign vendor -> in progress -> resolve -> close -> rate -> audit history & SLA escalation")
    void shouldExecuteCompleteComplaintAndSlaFlow() throws Exception {
        long suffix = System.nanoTime();

        // 1. Setup Block, Flat, Resident, and Vendor
        MvcResult blockRes = mockMvc.perform(post("/api/v1/blocks")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateBlockRequest("CmpTower_" + suffix, "Desc", 5))))
                .andExpect(status().isCreated())
                .andReturn();
        Long blockId = objectMapper.readValue(blockRes.getResponse().getContentAsString(), BlockResponse.class).id();

        MvcResult flatRes = mockMvc.perform(post("/api/v1/flats")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateFlatRequest(blockId, "C-101", 1, FlatType.TWO_BHK))))
                .andExpect(status().isCreated())
                .andReturn();
        Long flatId = objectMapper.readValue(flatRes.getResponse().getContentAsString(), FlatResponse.class).id();

        mockMvc.perform(post("/api/v1/residents/assign")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new AssignResidentRequest(residentUser.getId(), flatId, ResidentType.OWNER, LocalDate.now(), true))))
                .andExpect(status().isCreated());

        String vendorPhone = "+9188" + String.format("%08d", suffix % 100000000L);
        MvcResult vendorRes = mockMvc.perform(post("/api/v1/vendors")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new CreateVendorRequest("QuickFix Electricals", VendorServiceType.ELECTRICIAN, vendorPhone, "qf@vendor.com"))))
                .andExpect(status().isCreated())
                .andReturn();
        Long vendorId = objectMapper.readValue(vendorRes.getResponse().getContentAsString(), VendorResponse.class).id();

        // 2. Resident raises HIGH priority complaint
        CreateComplaintRequest createReq = new CreateComplaintRequest(
                flatId, ComplaintCategory.ELECTRICAL, ComplaintPriority.HIGH,
                "Power socket sparking", "Main hall 16A power socket sparks whenever AC is turned on.");

        MvcResult cmpRes = mockMvc.perform(post("/api/v1/complaints")
                        .header("Authorization", "Bearer " + residentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status", is("OPEN")))
                .andExpect(jsonPath("$.slaBreached", is(false)))
                .andExpect(jsonPath("$.slaDueAt", notNullValue()))
                .andReturn();
        Long complaintId = objectMapper.readValue(cmpRes.getResponse().getContentAsString(), ComplaintResponse.class).id();

        // 3. Admin assigns Vendor -> status becomes ASSIGNED
        mockMvc.perform(patch("/api/v1/complaints/" + complaintId + "/assign")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AssignComplaintRequest(vendorId, "Dispatched technician"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("ASSIGNED")))
                .andExpect(jsonPath("$.assignedVendorId", is(vendorId.intValue())));

        // 4. Admin updates to IN_PROGRESS and then RESOLVED
        mockMvc.perform(patch("/api/v1/complaints/" + complaintId + "/status")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateComplaintStatusRequest(ComplaintStatus.IN_PROGRESS, "Inspecting wiring"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("IN_PROGRESS")));

        mockMvc.perform(patch("/api/v1/complaints/" + complaintId + "/status")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateComplaintStatusRequest(ComplaintStatus.RESOLVED, "Replaced faulty socket"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("RESOLVED")))
                .andExpect(jsonPath("$.resolvedAt", notNullValue()));

        // 5. Resident closes and rates the resolved complaint
        mockMvc.perform(patch("/api/v1/complaints/" + complaintId + "/status")
                        .header("Authorization", "Bearer " + residentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateComplaintStatusRequest(ComplaintStatus.CLOSED, "Confirmed working"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("CLOSED")));

        mockMvc.perform(post("/api/v1/complaints/" + complaintId + "/rate")
                        .header("Authorization", "Bearer " + residentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RateComplaintRequest(5, "Very prompt!"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.residentRating", is(5)));

        // Verify vendor rating & jobs completed updated
        mockMvc.perform(get("/api/v1/vendors/" + vendorId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.averageRating", is(5.0)))
                .andExpect(jsonPath("$.totalJobsCompleted", is(1)));

        // 6. Verify Complaint History has 5 chronological entries (OPEN -> ASSIGNED -> IN_PROGRESS -> RESOLVED -> CLOSED)
        mockMvc.perform(get("/api/v1/complaints/" + complaintId + "/history")
                        .header("Authorization", "Bearer " + residentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(5)))
                .andExpect(jsonPath("$[0].toStatus", is("OPEN")))
                .andExpect(jsonPath("$[1].toStatus", is("ASSIGNED")))
                .andExpect(jsonPath("$[2].toStatus", is("IN_PROGRESS")))
                .andExpect(jsonPath("$[3].toStatus", is("RESOLVED")))
                .andExpect(jsonPath("$[4].toStatus", is("CLOSED")));

        // 7. Raise another complaint, force SLA expiry, and verify escalation endpoint
        MvcResult cmp2Res = mockMvc.perform(post("/api/v1/complaints")
                        .header("Authorization", "Bearer " + residentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateComplaintRequest(
                                flatId, ComplaintCategory.PLUMBING, ComplaintPriority.HIGH,
                                "Leaking bathroom tap", "Tap drips continuously day and night."))))
                .andExpect(status().isCreated())
                .andReturn();
        Long cmp2Id = objectMapper.readValue(cmp2Res.getResponse().getContentAsString(), ComplaintResponse.class).id();

        Complaint cmp2 = complaintRepository.findById(cmp2Id).orElseThrow();
        cmp2.setSlaDueAt(LocalDateTime.now().minusHours(1));
        complaintRepository.save(cmp2);

        mockMvc.perform(post("/api/v1/complaints/escalate-breached")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.escalatedCount", greaterThanOrEqualTo(1)));

        mockMvc.perform(get("/api/v1/complaints/" + cmp2Id)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("ESCALATED")))
                .andExpect(jsonPath("$.slaBreached", is(true)));
    }
}
