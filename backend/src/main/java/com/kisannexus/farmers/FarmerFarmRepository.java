package com.kisannexus.farmers;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface FarmerFarmRepository extends JpaRepository<FarmerFarm, Long> {

    List<FarmerFarm> findByFarmerIdOrderByCreatedAtDesc(Long farmerId);

    Optional<FarmerFarm> findByIdAndFarmerId(Long id, Long farmerId);

    boolean existsByFarmerIdAndFarmNameIgnoreCase(Long farmerId, String farmName);

    boolean existsByFarmerIdAndFarmNameIgnoreCaseAndIdNot(Long farmerId, String farmName, Long id);
}
