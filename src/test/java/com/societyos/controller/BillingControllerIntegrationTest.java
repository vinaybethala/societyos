package com.societyos.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.societyos.dto.request.*;
import com.societyos.dto.response.*;
import com.societyos.entity.Role;
import com.societyos.entity.User;
import com.societyos.entity.enums.FlatType;
import com.societyos.entity.enums.ResidentType;
import com.societyos.entity.enums.RoleType;
import com.societyos.entity.enums.UserStatus;
import com.societyos.repository.RoleRepository;
import com.societyos.repository.UserRepository;
import com.societyos.security.JwtService;
import com.societyos.security.UserPrincipal;
import com.societyos.service.BillingService;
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

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class BillingControllerIntegrationTest {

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

    @Autowired
    private BillingService billingService;

    private String adminToken;
    private String residentToken;
    private String otherResidentToken;
    private User residentUser;

    @BeforeEach
    void setUp() {
        Role adminRole = roleRepository.findByName(RoleType.ROLE_ADMIN).orElseGet(() ->
                roleRepository.save(new Role(RoleType.ROLE_ADMIN, "Admin")));
        Role residentRole = roleRepository.findByName(RoleType.ROLE_RESIDENT).orElseGet(() ->
                roleRepository.save(new Role(RoleType.ROLE_RESIDENT, "Resident")));

        long suffix = System.nanoTime();

        User admin = User.builder()
                .username("admin_bill_" + suffix)
                .email("admin_bill_" + suffix + "@societyos.com")
                .passwordHash(passwordEncoder.encode("AdminPass"))
                .fullName("Billing Admin")
                .status(UserStatus.ACTIVE)
                .roles(Set.of(adminRole))
                .build();
        admin = userRepository.save(admin);
        adminToken = jwtService.generateToken(UserPrincipal.create(admin));

        residentUser = User.builder()
                .username("res_bill_" + suffix)
                .email("res_bill_" + suffix + "@societyos.com")
                .passwordHash(passwordEncoder.encode("ResPass"))
                .fullName("Billing Resident")
                .status(UserStatus.ACTIVE)
                .roles(Set.of(residentRole))
                .build();
        residentUser = userRepository.save(residentUser);
        residentToken = jwtService.generateToken(UserPrincipal.create(residentUser));

        User otherResident = User.builder()
                .username("other_bill_" + suffix)
                .email("other_bill_" + suffix + "@societyos.com")
                .passwordHash(passwordEncoder.encode("ResPass"))
                .fullName("Other Resident")
                .status(UserStatus.ACTIVE)
                .roles(Set.of(residentRole))
                .build();
        otherResident = userRepository.save(otherResident);
        otherResidentToken = jwtService.generateToken(UserPrincipal.create(otherResident));
    }

    @Test
    @DisplayName("Complete Billing Flow: plan -> idempotent monthly billing -> resident pay with idempotency -> reports")
    void shouldExecuteCompleteBillingAndPaymentFlow() throws Exception {
        long suffix = System.nanoTime();

        // 1. Admin defines maintenance plan for TWO_BHK
        UpsertMaintenancePlanRequest planRequest = new UpsertMaintenancePlanRequest(
                FlatType.TWO_BHK, new BigDecimal("3500.00"), 5, new BigDecimal("250.00"), 5, true);

        mockMvc.perform(post("/api/v1/billing-plans")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(planRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.flatType", is("TWO_BHK")))
                .andExpect(jsonPath("$.monthlyAmount", is(3500.00)));

        // 2. Admin creates Block, Flat, and assigns Resident
        MvcResult blockRes = mockMvc.perform(post("/api/v1/blocks")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateBlockRequest("BillTower_" + suffix, "Desc", 5))))
                .andExpect(status().isCreated())
                .andReturn();
        Long blockId = objectMapper.readValue(blockRes.getResponse().getContentAsString(), BlockResponse.class).id();

        MvcResult flatRes = mockMvc.perform(post("/api/v1/flats")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateFlatRequest(blockId, "B-101", 1, FlatType.TWO_BHK))))
                .andExpect(status().isCreated())
                .andReturn();
        Long flatId = objectMapper.readValue(flatRes.getResponse().getContentAsString(), FlatResponse.class).id();

        mockMvc.perform(post("/api/v1/residents/assign")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new AssignResidentRequest(residentUser.getId(), flatId, ResidentType.OWNER, LocalDate.now(), true))))
                .andExpect(status().isCreated());

        // 3. Trigger monthly billing for 2026-11 (first time)
        MvcResult gen1 = mockMvc.perform(post("/api/v1/invoices/generate-monthly")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("billingMonth", "2026-11"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.billingMonth", is("2026-11")))
                .andExpect(jsonPath("$.invoicesCreated", greaterThanOrEqualTo(1)))
                .andReturn();
        BillingGenerationSummaryResponse summary1 = objectMapper.readValue(
                gen1.getResponse().getContentAsString(), BillingGenerationSummaryResponse.class);

        // 4. Trigger monthly billing AGAIN for 2026-11 -> MUST create 0 new invoices (idempotent!)
        mockMvc.perform(post("/api/v1/invoices/generate-monthly")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("billingMonth", "2026-11"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.invoicesCreated", is(0)))
                .andExpect(jsonPath("$.skippedAlreadyBilled", greaterThanOrEqualTo(summary1.invoicesCreated())));

        // 5. Resident checks /my-invoices
        MvcResult myInvRes = mockMvc.perform(get("/api/v1/invoices/my-invoices")
                        .header("Authorization", "Bearer " + residentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].status", is("PENDING")))
                .andReturn();

        String myInvJson = myInvRes.getResponse().getContentAsString();
        Long invoiceId = objectMapper.readTree(myInvJson).get("content").get(0).get("id").asLong();

        // 6. Another resident tries to view or pay -> 403 Forbidden
        mockMvc.perform(get("/api/v1/invoices/" + invoiceId)
                        .header("Authorization", "Bearer " + otherResidentToken))
                .andExpect(status().isForbidden());

        // 7. Resident pays invoice with Idempotency-Key
        String idemKey = "pay-" + suffix;
        PayInvoiceRequest payReq = new PayInvoiceRequest(new BigDecimal("3500.00"), "MOCK_UPI");

        MvcResult pay1 = mockMvc.perform(post("/api/v1/invoices/" + invoiceId + "/pay")
                        .header("Authorization", "Bearer " + residentToken)
                        .header("Idempotency-Key", idemKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.invoiceStatus", is("PAID")))
                .andExpect(jsonPath("$.paymentStatus", is("SUCCESS")))
                .andReturn();
        PaymentResponse payment1 = objectMapper.readValue(pay1.getResponse().getContentAsString(), PaymentResponse.class);

        // 8. Retry same Idempotency-Key -> returns exact same payment reference without double charging
        MvcResult pay2 = mockMvc.perform(post("/api/v1/invoices/" + invoiceId + "/pay")
                        .header("Authorization", "Bearer " + residentToken)
                        .header("Idempotency-Key", idemKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payReq)))
                .andExpect(status().isOk())
                .andReturn();
        PaymentResponse payment2 = objectMapper.readValue(pay2.getResponse().getContentAsString(), PaymentResponse.class);
        assertThat(payment2.paymentReference()).isEqualTo(payment1.paymentReference());

        // 9. Admin generates another month (2026-10) whose due date is past, then triggers overdue check -> appears in defaulters
        mockMvc.perform(post("/api/v1/invoices/generate-monthly")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("billingMonth", "2026-10"))
                .andExpect(status().isOk());

        int overdueCount = billingService.markOverdueAndApplyLateFees(LocalDate.of(2026, 10, 15));
        assertThat(overdueCount).isGreaterThanOrEqualTo(1);

        mockMvc.perform(get("/api/v1/reports/defaulters")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", not(empty())))
                .andExpect(jsonPath("$[0].outstandingAmount", greaterThan(3500.0)));

        // 10. Admin checks collection summary for 2026-11
        mockMvc.perform(get("/api/v1/reports/collections")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("month", "2026-11"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paidInvoices", greaterThanOrEqualTo(1)));
    }
}
