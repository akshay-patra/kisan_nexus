package com.kisannexus.farmers;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CultivationActivityRepository extends JpaRepository<CultivationActivity, Long> {

    List<CultivationActivity> findByFarmerCropIdOrderByActivityDateDescCreatedAtDesc(Long cropId);

    void deleteByFarmerCropId(Long cropId);
}
