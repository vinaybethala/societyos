package com.societyos.config;

import com.societyos.entity.*;
import com.societyos.entity.enums.FlatType;
import com.societyos.entity.enums.RoleType;
import com.societyos.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DemoDataSeederTest {

    @Mock
    private BlockRepository blockRepository;
    @Mock
    private FlatRepository flatRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private RoleRepository roleRepository;
    @Mock
    private ResidentRepository residentRepository;
    @Mock
    private VendorRepository vendorRepository;
    @Mock
    private MaintenancePlanRepository planRepository;
    @Mock
    private PasswordEncoder passwordEncoder;

    private DemoDataSeeder seeder;

    @BeforeEach
    void setUp() {
        seeder = new DemoDataSeeder(
                blockRepository, flatRepository, userRepository, roleRepository,
                residentRepository, vendorRepository, planRepository, passwordEncoder);
    }

    @Test
    @DisplayName("Should skip seeding when disabled")
    void shouldSkipWhenDisabled() {
        ReflectionTestUtils.setField(seeder, "demoSeedEnabled", false);
        seeder.run();
        verifyNoInteractions(blockRepository, flatRepository);
    }

    @Test
    @DisplayName("Should be idempotent and skip when blocks already exist")
    void shouldSkipWhenDataAlreadyExists() {
        ReflectionTestUtils.setField(seeder, "demoSeedEnabled", true);
        when(blockRepository.count()).thenReturn(2L);

        seeder.run();

        verify(blockRepository, never()).save(any());
        verifyNoInteractions(flatRepository, residentRepository);
    }

    @Test
    @DisplayName("Should seed demo blocks, flats, users, plans, and vendors when enabled and empty")
    void shouldSeedDemoDataWhenEmpty() {
        ReflectionTestUtils.setField(seeder, "demoSeedEnabled", true);
        when(blockRepository.count()).thenReturn(0L);
        when(blockRepository.save(any(Block.class))).thenAnswer(inv -> inv.getArgument(0));
        when(flatRepository.save(any(Flat.class))).thenAnswer(inv -> inv.getArgument(0));
        when(roleRepository.findByName(RoleType.ROLE_RESIDENT))
                .thenReturn(Optional.of(new Role(RoleType.ROLE_RESIDENT, "Resident")));
        when(roleRepository.findByName(RoleType.ROLE_SECURITY))
                .thenReturn(Optional.of(new Role(RoleType.ROLE_SECURITY, "Security")));
        when(userRepository.findByUsername(anyString())).thenReturn(Optional.empty());
        when(passwordEncoder.encode(anyString())).thenReturn("encoded");
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));
        when(planRepository.existsByFlatType(any(FlatType.class))).thenReturn(false);
        when(vendorRepository.existsByPhone(anyString())).thenReturn(false);

        seeder.run();

        verify(blockRepository, times(2)).save(any(Block.class));
        verify(flatRepository, times(3)).save(any(Flat.class));
        verify(residentRepository, times(1)).save(any(Resident.class));
        verify(planRepository, times(2)).save(any(MaintenancePlan.class));
        verify(vendorRepository, times(2)).save(any(Vendor.class));
    }
}
