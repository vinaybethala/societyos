package com.societyos.config;

import com.societyos.entity.*;
import com.societyos.entity.enums.*;
import com.societyos.repository.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Set;

@Component
@Order(2)
public class DemoDataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);

    private final BlockRepository blockRepository;
    private final FlatRepository flatRepository;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final ResidentRepository residentRepository;
    private final VendorRepository vendorRepository;
    private final MaintenancePlanRepository planRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${societyos.seed.demo.enabled:false}")
    private boolean demoSeedEnabled;

    public DemoDataSeeder(BlockRepository blockRepository,
                          FlatRepository flatRepository,
                          UserRepository userRepository,
                          RoleRepository roleRepository,
                          ResidentRepository residentRepository,
                          VendorRepository vendorRepository,
                          MaintenancePlanRepository planRepository,
                          PasswordEncoder passwordEncoder) {
        this.blockRepository = blockRepository;
        this.flatRepository = flatRepository;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.residentRepository = residentRepository;
        this.vendorRepository = vendorRepository;
        this.planRepository = planRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (!demoSeedEnabled) {
            return;
        }

        if (blockRepository.count() > 0) {
            log.info("Demo society data already exists. Skipping demo seeding.");
            return;
        }

        log.info("Seeding SocietyOS demo data...");

        // 1. Seed Blocks & Flats
        Block towerA = blockRepository.save(new Block("Tower A", "East Wing Residential Tower", 10));
        Block towerB = blockRepository.save(new Block("Tower B", "West Wing Residential Tower", 12));

        Flat a101 = flatRepository.save(new Flat(towerA, "A-101", 1, FlatType.TWO_BHK, FlatStatus.OCCUPIED));
        flatRepository.save(new Flat(towerA, "A-102", 1, FlatType.TWO_BHK, FlatStatus.VACANT));
        flatRepository.save(new Flat(towerB, "B-201", 2, FlatType.THREE_BHK, FlatStatus.VACANT));

        // 2. Seed Demo Resident and Security Guard
        Role residentRole = roleRepository.findByName(RoleType.ROLE_RESIDENT)
                .orElseGet(() -> roleRepository.save(new Role(RoleType.ROLE_RESIDENT, "Resident")));
        Role securityRole = roleRepository.findByName(RoleType.ROLE_SECURITY)
                .orElseGet(() -> roleRepository.save(new Role(RoleType.ROLE_SECURITY, "Security")));

        User residentUser = userRepository.findByUsername("resident").orElseGet(() ->
                userRepository.save(User.builder()
                        .username("resident")
                        .email("resident@societyos.com")
                        .passwordHash(passwordEncoder.encode("Resident@123"))
                        .fullName("Aarav Mehta")
                        .phone("+919876500001")
                        .status(UserStatus.ACTIVE)
                        .roles(Set.of(residentRole))
                        .build()));

        userRepository.findByUsername("security").orElseGet(() ->
                userRepository.save(User.builder()
                        .username("security")
                        .email("security@societyos.com")
                        .passwordHash(passwordEncoder.encode("Security@123"))
                        .fullName("Vikram Singh (Gate 1)")
                        .phone("+919876500002")
                        .status(UserStatus.ACTIVE)
                        .roles(Set.of(securityRole))
                        .build()));

        residentRepository.save(Resident.builder()
                .user(residentUser)
                .flat(a101)
                .residentType(ResidentType.OWNER)
                .moveInDate(LocalDate.now().minusMonths(6))
                .isPrimaryContact(true)
                .status(ResidentStatus.ACTIVE)
                .build());

        // 3. Seed Maintenance Plans
        if (!planRepository.existsByFlatType(FlatType.TWO_BHK)) {
            planRepository.save(MaintenancePlan.builder()
                    .flatType(FlatType.TWO_BHK)
                    .monthlyAmount(new BigDecimal("3500.00"))
                    .dueDayOfMonth(5)
                    .lateFeeAmount(new BigDecimal("250.00"))
                    .lateFeeGraceDays(5)
                    .active(true)
                    .build());
        }
        if (!planRepository.existsByFlatType(FlatType.THREE_BHK)) {
            planRepository.save(MaintenancePlan.builder()
                    .flatType(FlatType.THREE_BHK)
                    .monthlyAmount(new BigDecimal("5000.00"))
                    .dueDayOfMonth(5)
                    .lateFeeAmount(new BigDecimal("350.00"))
                    .lateFeeGraceDays(5)
                    .active(true)
                    .build());
        }

        // 4. Seed Vendors
        if (!vendorRepository.existsByPhone("+919800000101")) {
            vendorRepository.save(Vendor.builder()
                    .name("Ramesh Plumbing Services")
                    .serviceType(VendorServiceType.PLUMBER)
                    .phone("+919800000101")
                    .email("ramesh.plumbing@societyos.com")
                    .status(VendorStatus.ACTIVE)
                    .build());
        }
        if (!vendorRepository.existsByPhone("+919800000102")) {
            vendorRepository.save(Vendor.builder()
                    .name("SparkCare Electricals")
                    .serviceType(VendorServiceType.ELECTRICIAN)
                    .phone("+919800000102")
                    .email("sparkcare@societyos.com")
                    .status(VendorStatus.ACTIVE)
                    .build());
        }

        log.info("Demo data seeded: Tower A/B, Flats A-101/A-102/B-201, users (resident, security), plans, and vendors.");
    }
}
