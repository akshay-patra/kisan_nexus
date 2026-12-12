package com.kisannexus.farmers;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface FarmerCropRepository extends JpaRepository<FarmerCrop, Long> {

    @Query("""
        SELECT c
        FROM FarmerCrop c
        LEFT JOIN FETCH c.farm
        LEFT JOIN FETCH c.product
        WHERE c.farmer.id = :farmerId
        ORDER BY c.createdAt DESC
        """)
    List<FarmerCrop> findWithFarmByFarmerIdOrderByCreatedAtDesc(@Param("farmerId") Long farmerId);

    @Query("""
        SELECT c
        FROM FarmerCrop c
        LEFT JOIN FETCH c.farm
        LEFT JOIN FETCH c.product
        WHERE c.id = :id AND c.farmer.id = :farmerId
        """)
    Optional<FarmerCrop> findWithFarmByIdAndFarmerId(@Param("id") Long id, @Param("farmerId") Long farmerId);

    long countByFarmId(Long farmId);
}
