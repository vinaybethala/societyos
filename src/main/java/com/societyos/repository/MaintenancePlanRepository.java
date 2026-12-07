package com.societyos.repository;

import com.societyos.entity.MaintenancePlan;
import com.societyos.entity.enums.FlatType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface MaintenancePlanRepository extends JpaRepository<MaintenancePlan, Long> {

    Optional<MaintenancePlan> findByFlatType(FlatType flatType);

    List<MaintenancePlan> findByActiveTrue();

    boolean existsByFlatType(FlatType flatType);
}
