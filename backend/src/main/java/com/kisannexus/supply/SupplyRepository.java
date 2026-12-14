package com.kisannexus.supply;

import com.kisannexus.common.enums.SupplyStatus;
import com.kisannexus.common.enums.IdentityStatus;
import com.kisannexus.common.enums.RoleStatus;
import com.kisannexus.common.enums.SupplyEvidenceStatus;

import jakarta.persistence.LockModeType;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface SupplyRepository extends JpaRepository<SupplyListing, Long> {

    List<SupplyListing> findByFarmerId(Long farmerId);

    @Query("SELECT s FROM SupplyListing s JOIN FETCH s.product WHERE s.farmer.id = :farmerId ORDER BY s.createdAt DESC, s.id DESC")
    List<SupplyListing> findWithProductByFarmerIdOrderByCreatedAtDesc(@Param("farmerId") Long farmerId);

    @Query("""
        SELECT s
        FROM SupplyListing s
        JOIN FETCH s.product p
        JOIN FETCH s.farmer f
        JOIN FETCH f.roleAccount ra
        JOIN FETCH ra.user u
        LEFT JOIN FETCH s.farm
        LEFT JOIN FETCH s.crop
        ORDER BY s.createdAt DESC, s.id DESC
        """)
    List<SupplyListing> findAllWithDetailsOrderByCreatedAtDesc();

    @Query("""
        SELECT s
        FROM SupplyListing s
        JOIN FETCH s.product p
        JOIN FETCH s.farmer f
        JOIN FETCH f.roleAccount ra
        JOIN FETCH ra.user u
        LEFT JOIN FETCH s.farm
        LEFT JOIN FETCH s.crop
        WHERE s.id = :id
        """)
    Optional<SupplyListing> findWithDetailsById(@Param("id") Long id);

    List<SupplyListing> findByFarmerRoleAccountId(Long roleAccountId);

    Optional<SupplyListing> findByIdAndFarmerRoleAccountId(Long id, Long roleAccountId);

    boolean existsByIdAndFarmerRoleAccountId(Long id, Long roleAccountId);

    List<SupplyListing> findByStatusIn(Collection<SupplyStatus> statuses);

    List<SupplyListing> findByProductIdAndStatus(Long productId,
                                                 SupplyStatus status);

    // Commented by agent, reason: PostgreSQL throws "function lower(bytea) does not exist" for untyped null String parameters in searchMarketplace value & countQuery; replaced with explicit CAST(:param AS string)
    // AND (:q IS NULL OR LOWER(p.name) LIKE LOWER(CONCAT('%', :q, '%'))
    //      OR LOWER(u.fullName) LIKE LOWER(CONCAT('%', :q, '%'))
    //      OR LOWER(COALESCE(f.district, '')) LIKE LOWER(CONCAT('%', :q, '%'))
    //      OR LOWER(COALESCE(f.state, '')) LIKE LOWER(CONCAT('%', :q, '%'))
    //      OR LOWER(COALESCE(s.cropVariety, '')) LIKE LOWER(CONCAT('%', :q, '%')))
    // AND (:category IS NULL OR LOWER(COALESCE(p.category, '')) = LOWER(:category))
    // AND (:variety IS NULL OR LOWER(COALESCE(s.cropVariety, p.variety, '')) LIKE LOWER(CONCAT('%', :variety, '%')))
    // AND (:district IS NULL OR LOWER(COALESCE(f.district, '')) LIKE LOWER(CONCAT('%', :district, '%')))
    // AND (:state IS NULL OR LOWER(COALESCE(f.state, '')) LIKE LOWER(CONCAT('%', :state, '%')))
    // End commented by agent
    @Query(value = """
        SELECT s
        FROM SupplyListing s
        JOIN s.product p
        JOIN s.farmer f
        JOIN f.roleAccount ra
        JOIN ra.user u
        WHERE s.status IN :statuses
          AND s.verificationStatus = com.kisannexus.common.enums.SupplyEvidenceStatus.EVIDENCE_ACCEPTED
          AND s.inspectionStatus <> com.kisannexus.common.enums.InspectionStatus.FAILED
          AND s.availableFrom <= :today
          AND (s.availableUntil IS NULL OR s.availableUntil >= :today)
          AND (s.quantityAvailable - s.quantityReserved) > 0
          AND p.active = true
          AND ra.roleStatus = :roleStatus
          AND u.identityStatus = :identityStatus
          AND (CAST(:q AS string) IS NULL OR LOWER(p.name) LIKE LOWER(CONCAT('%', CAST(:q AS string), '%'))
               OR LOWER(u.fullName) LIKE LOWER(CONCAT('%', CAST(:q AS string), '%'))
               OR LOWER(COALESCE(f.district, '')) LIKE LOWER(CONCAT('%', CAST(:q AS string), '%'))
               OR LOWER(COALESCE(f.state, '')) LIKE LOWER(CONCAT('%', CAST(:q AS string), '%'))
               OR LOWER(COALESCE(s.cropVariety, '')) LIKE LOWER(CONCAT('%', CAST(:q AS string), '%')))
          AND (CAST(:category AS string) IS NULL OR LOWER(COALESCE(p.category, '')) = LOWER(CAST(:category AS string)))
          AND (CAST(:variety AS string) IS NULL OR LOWER(COALESCE(s.cropVariety, p.variety, '')) LIKE LOWER(CONCAT('%', CAST(:variety AS string), '%')))
          AND (:minPrice IS NULL OR s.expectedPricePerUnit >= :minPrice)
          AND (:maxPrice IS NULL OR s.expectedPricePerUnit <= :maxPrice)
          AND (:minQuantity IS NULL OR (s.quantityAvailable - s.quantityReserved) >= :minQuantity)
          AND (:maxQuantity IS NULL OR (s.quantityAvailable - s.quantityReserved) <= :maxQuantity)
          AND (CAST(:district AS string) IS NULL OR LOWER(COALESCE(f.district, '')) LIKE LOWER(CONCAT('%', CAST(:district AS string), '%')))
          AND (CAST(:state AS string) IS NULL OR LOWER(COALESCE(f.state, '')) LIKE LOWER(CONCAT('%', CAST(:state AS string), '%')))
          AND (:harvestFrom IS NULL OR s.harvestDate >= :harvestFrom)
          AND (:harvestTo IS NULL OR s.harvestDate <= :harvestTo)
          AND (:availableFrom IS NULL OR s.availableFrom >= :availableFrom)
          AND (:availableTo IS NULL OR s.availableFrom <= :availableTo)
          AND (:cameraEvidence IS NULL OR
               (:cameraEvidence = true AND EXISTS (
                    SELECT i.id FROM SupplyListingImage i
                    WHERE i.listing = s AND UPPER(i.evidenceSource) = 'CAMERA_CAPTURE'
               )) OR
               (:cameraEvidence = false AND NOT EXISTS (
                    SELECT i.id FROM SupplyListingImage i
                    WHERE i.listing = s AND UPPER(i.evidenceSource) = 'CAMERA_CAPTURE'
               )))
          AND (:locationEvidence IS NULL OR
               (:locationEvidence = true AND EXISTS (
                    SELECT le.id FROM LocationEvidence le WHERE le.supplyListing = s
               )) OR
               (:locationEvidence = false AND NOT EXISTS (
                    SELECT le.id FROM LocationEvidence le WHERE le.supplyListing = s
               )))
          AND (:physicallyInspected IS NULL OR
               (:physicallyInspected = true AND EXISTS (
                    SELECT qi.id FROM QualityInspection qi
                    WHERE qi.supplyListing = s AND qi.inspectionStatus = :passedInspection
               )) OR
               (:physicallyInspected = false AND NOT EXISTS (
                    SELECT qi.id FROM QualityInspection qi
                    WHERE qi.supplyListing = s AND qi.inspectionStatus = :passedInspection
               )))
          AND (:farmerVerified IS NULL OR
               (:farmerVerified = true AND f.verificationStatus = :verified) OR
               (:farmerVerified = false AND f.verificationStatus <> :verified))
          AND (:evidenceAccepted IS NULL OR
               (:evidenceAccepted = true AND s.verificationStatus = :acceptedEvidence) OR
               (:evidenceAccepted = false AND s.verificationStatus <> :acceptedEvidence))
          AND (:supplierId IS NULL OR f.id = :supplierId)
        """,
        countQuery = """
        SELECT COUNT(s)
        FROM SupplyListing s
        JOIN s.product p
        JOIN s.farmer f
        JOIN f.roleAccount ra
        JOIN ra.user u
        WHERE s.status IN :statuses
          AND s.verificationStatus = com.kisannexus.common.enums.SupplyEvidenceStatus.EVIDENCE_ACCEPTED
          AND s.inspectionStatus <> com.kisannexus.common.enums.InspectionStatus.FAILED
          AND s.availableFrom <= :today
          AND (s.availableUntil IS NULL OR s.availableUntil >= :today)
          AND (s.quantityAvailable - s.quantityReserved) > 0
          AND p.active = true
          AND ra.roleStatus = :roleStatus
          AND u.identityStatus = :identityStatus
          AND (CAST(:q AS string) IS NULL OR LOWER(p.name) LIKE LOWER(CONCAT('%', CAST(:q AS string), '%'))
               OR LOWER(u.fullName) LIKE LOWER(CONCAT('%', CAST(:q AS string), '%'))
               OR LOWER(COALESCE(f.district, '')) LIKE LOWER(CONCAT('%', CAST(:q AS string), '%'))
               OR LOWER(COALESCE(f.state, '')) LIKE LOWER(CONCAT('%', CAST(:q AS string), '%'))
               OR LOWER(COALESCE(s.cropVariety, '')) LIKE LOWER(CONCAT('%', CAST(:q AS string), '%')))
          AND (CAST(:category AS string) IS NULL OR LOWER(COALESCE(p.category, '')) = LOWER(CAST(:category AS string)))
          AND (CAST(:variety AS string) IS NULL OR LOWER(COALESCE(s.cropVariety, p.variety, '')) LIKE LOWER(CONCAT('%', CAST(:variety AS string), '%')))
          AND (:minPrice IS NULL OR s.expectedPricePerUnit >= :minPrice)
          AND (:maxPrice IS NULL OR s.expectedPricePerUnit <= :maxPrice)
          AND (:minQuantity IS NULL OR (s.quantityAvailable - s.quantityReserved) >= :minQuantity)
          AND (:maxQuantity IS NULL OR (s.quantityAvailable - s.quantityReserved) <= :maxQuantity)
          AND (CAST(:district AS string) IS NULL OR LOWER(COALESCE(f.district, '')) LIKE LOWER(CONCAT('%', CAST(:district AS string), '%')))
          AND (CAST(:state AS string) IS NULL OR LOWER(COALESCE(f.state, '')) LIKE LOWER(CONCAT('%', CAST(:state AS string), '%')))
          AND (:harvestFrom IS NULL OR s.harvestDate >= :harvestFrom)
          AND (:harvestTo IS NULL OR s.harvestDate <= :harvestTo)
          AND (:availableFrom IS NULL OR s.availableFrom >= :availableFrom)
          AND (:availableTo IS NULL OR s.availableFrom <= :availableTo)
          AND (:cameraEvidence IS NULL OR
               (:cameraEvidence = true AND EXISTS (
                    SELECT i.id FROM SupplyListingImage i
                    WHERE i.listing = s AND UPPER(i.evidenceSource) = 'CAMERA_CAPTURE'
               )) OR
               (:cameraEvidence = false AND NOT EXISTS (
                    SELECT i.id FROM SupplyListingImage i
                    WHERE i.listing = s AND UPPER(i.evidenceSource) = 'CAMERA_CAPTURE'
               )))
          AND (:locationEvidence IS NULL OR
               (:locationEvidence = true AND EXISTS (
                    SELECT le.id FROM LocationEvidence le WHERE le.supplyListing = s
               )) OR
               (:locationEvidence = false AND NOT EXISTS (
                    SELECT le.id FROM LocationEvidence le WHERE le.supplyListing = s
               )))
          AND (:physicallyInspected IS NULL OR
               (:physicallyInspected = true AND EXISTS (
                    SELECT qi.id FROM QualityInspection qi
                    WHERE qi.supplyListing = s AND qi.inspectionStatus = :passedInspection
               )) OR
               (:physicallyInspected = false AND NOT EXISTS (
                    SELECT qi.id FROM QualityInspection qi
                    WHERE qi.supplyListing = s AND qi.inspectionStatus = :passedInspection
               )))
          AND (:farmerVerified IS NULL OR
               (:farmerVerified = true AND f.verificationStatus = :verified) OR
               (:farmerVerified = false AND f.verificationStatus <> :verified))
          AND (:evidenceAccepted IS NULL OR
               (:evidenceAccepted = true AND s.verificationStatus = :acceptedEvidence) OR
               (:evidenceAccepted = false AND s.verificationStatus <> :acceptedEvidence))
          AND (:supplierId IS NULL OR f.id = :supplierId)
        """)
    Page<SupplyListing> searchMarketplace(
            @Param("statuses") Collection<SupplyStatus> statuses,
            @Param("today") java.time.LocalDate today,
            @Param("q") String q,
            @Param("category") String category,
            @Param("variety") String variety,
            @Param("minPrice") BigDecimal minPrice,
            @Param("maxPrice") BigDecimal maxPrice,
            @Param("minQuantity") BigDecimal minQuantity,
            @Param("maxQuantity") BigDecimal maxQuantity,
            @Param("district") String district,
            @Param("state") String state,
            @Param("harvestFrom") java.time.LocalDate harvestFrom,
            @Param("harvestTo") java.time.LocalDate harvestTo,
            @Param("availableFrom") java.time.LocalDate availableFrom,
            @Param("availableTo") java.time.LocalDate availableTo,
            @Param("cameraEvidence") Boolean cameraEvidence,
            @Param("locationEvidence") Boolean locationEvidence,
            @Param("physicallyInspected") Boolean physicallyInspected,
            @Param("farmerVerified") Boolean farmerVerified,
            @Param("evidenceAccepted") Boolean evidenceAccepted,
            @Param("supplierId") Long supplierId,
            @Param("roleStatus") RoleStatus roleStatus,
            @Param("identityStatus") IdentityStatus identityStatus,
            @Param("passedInspection") com.kisannexus.common.enums.InspectionStatus passedInspection,
            @Param("verified") com.kisannexus.common.enums.VerificationStatus verified,
            @Param("acceptedEvidence") SupplyEvidenceStatus acceptedEvidence,
            Pageable pageable
    );

    @Query("""
        SELECT s
        FROM SupplyListing s
        JOIN s.product p
        JOIN s.farmer f
        JOIN f.roleAccount ra
        JOIN ra.user u
        WHERE s.id = :id
          AND s.status IN :statuses
          AND s.verificationStatus = com.kisannexus.common.enums.SupplyEvidenceStatus.EVIDENCE_ACCEPTED
          AND s.inspectionStatus <> com.kisannexus.common.enums.InspectionStatus.FAILED
          AND s.availableFrom <= :today
          AND (s.availableUntil IS NULL OR s.availableUntil >= :today)
          AND (s.quantityAvailable - s.quantityReserved) > 0
          AND p.active = true
          AND ra.roleStatus = :roleStatus
          AND u.identityStatus = :identityStatus
        """)
    Optional<SupplyListing> findMarketplaceListingById(
            @Param("id") Long id,
            @Param("statuses") Collection<SupplyStatus> statuses,
            @Param("today") java.time.LocalDate today,
            @Param("roleStatus") RoleStatus roleStatus,
            @Param("identityStatus") IdentityStatus identityStatus
    );

    @Query("""
        SELECT s
        FROM SupplyListing s
        JOIN FETCH s.product p
        JOIN FETCH s.farmer f
        JOIN FETCH f.roleAccount ra
        JOIN FETCH ra.user u
        WHERE p.id = :productId
          AND p.active = true
          AND s.status IN :statuses
          AND s.verificationStatus = com.kisannexus.common.enums.SupplyEvidenceStatus.EVIDENCE_ACCEPTED
          AND s.inspectionStatus <> com.kisannexus.common.enums.InspectionStatus.FAILED
          AND s.availableFrom <= :today
          AND (s.availableUntil IS NULL OR s.availableUntil >= :today)
          AND (s.quantityAvailable - s.quantityReserved) > 0
          AND ra.roleStatus = :roleStatus
          AND u.identityStatus = :identityStatus
        ORDER BY s.createdAt DESC, s.id DESC
        """)
    List<SupplyListing> findMarketplaceListingsByProductId(
            @Param("productId") Long productId,
            @Param("statuses") Collection<SupplyStatus> statuses,
            @Param("today") java.time.LocalDate today,
            @Param("roleStatus") RoleStatus roleStatus,
            @Param("identityStatus") IdentityStatus identityStatus
    );

    @Query("""
        SELECT DISTINCT p.category
        FROM SupplyListing s
        JOIN s.product p
        JOIN s.farmer f
        JOIN f.roleAccount ra
        JOIN ra.user u
        WHERE s.status IN :statuses
          AND s.verificationStatus = com.kisannexus.common.enums.SupplyEvidenceStatus.EVIDENCE_ACCEPTED
          AND s.inspectionStatus <> com.kisannexus.common.enums.InspectionStatus.FAILED
          AND s.availableFrom <= :today
          AND (s.availableUntil IS NULL OR s.availableUntil >= :today)
          AND (s.quantityAvailable - s.quantityReserved) > 0
          AND p.active = true
          AND p.category IS NOT NULL
          AND p.category <> ''
          AND ra.roleStatus = :roleStatus
          AND u.identityStatus = :identityStatus
        ORDER BY p.category
        """)
    List<String> findMarketplaceCategories(
            @Param("statuses") Collection<SupplyStatus> statuses,
            @Param("today") java.time.LocalDate today,
            @Param("roleStatus") RoleStatus roleStatus,
            @Param("identityStatus") IdentityStatus identityStatus
    );

    // Commented by agent, reason: PostgreSQL throws "function lower(bytea) does not exist" for untyped null String parameters in findMarketplaceSuppliers value & countQuery; replaced with explicit CAST(:param AS string)
    // AND (:q IS NULL OR LOWER(u.fullName) LIKE LOWER(CONCAT('%', :q, '%')))
    // AND (:district IS NULL OR LOWER(COALESCE(f.district, '')) LIKE LOWER(CONCAT('%', :district, '%')))
    // AND (:state IS NULL OR LOWER(COALESCE(f.state, '')) LIKE LOWER(CONCAT('%', :state, '%')))
    // AND (:crop IS NULL OR LOWER(p.name) LIKE LOWER(CONCAT('%', :crop, '%')))
    // End commented by agent
    @Query(value = """
        SELECT f.id, u.fullName, f.district, f.state, f.verificationStatus, COUNT(DISTINCT s.id)
        FROM SupplyListing s
        JOIN s.product p
        JOIN s.farmer f
        JOIN f.roleAccount ra
        JOIN ra.user u
        WHERE s.status IN :statuses
          AND s.verificationStatus = com.kisannexus.common.enums.SupplyEvidenceStatus.EVIDENCE_ACCEPTED
          AND s.inspectionStatus <> com.kisannexus.common.enums.InspectionStatus.FAILED
          AND s.availableFrom <= :today
          AND (s.availableUntil IS NULL OR s.availableUntil >= :today)
          AND (s.quantityAvailable - s.quantityReserved) > 0
          AND p.active = true
          AND ra.roleStatus = :roleStatus
          AND u.identityStatus = :identityStatus
          AND (CAST(:q AS string) IS NULL OR LOWER(u.fullName) LIKE LOWER(CONCAT('%', CAST(:q AS string), '%')))
          AND (CAST(:district AS string) IS NULL OR LOWER(COALESCE(f.district, '')) LIKE LOWER(CONCAT('%', CAST(:district AS string), '%')))
          AND (CAST(:state AS string) IS NULL OR LOWER(COALESCE(f.state, '')) LIKE LOWER(CONCAT('%', CAST(:state AS string), '%')))
          AND (CAST(:crop AS string) IS NULL OR LOWER(p.name) LIKE LOWER(CONCAT('%', CAST(:crop AS string), '%')))
          AND (:verifiedOnly = false OR f.verificationStatus = :verified)
          GROUP BY f.id, u.fullName, f.district, f.state, f.verificationStatus
          ORDER BY u.fullName
        """,
        countQuery = """
        SELECT COUNT(DISTINCT f.id)
        FROM SupplyListing s
        JOIN s.product p
        JOIN s.farmer f
        JOIN f.roleAccount ra
        JOIN ra.user u
        WHERE s.status IN :statuses
          AND s.verificationStatus = com.kisannexus.common.enums.SupplyEvidenceStatus.EVIDENCE_ACCEPTED
          AND s.inspectionStatus <> com.kisannexus.common.enums.InspectionStatus.FAILED
          AND s.availableFrom <= :today
          AND (s.availableUntil IS NULL OR s.availableUntil >= :today)
          AND (s.quantityAvailable - s.quantityReserved) > 0
          AND p.active = true
          AND ra.roleStatus = :roleStatus
          AND u.identityStatus = :identityStatus
          AND (CAST(:q AS string) IS NULL OR LOWER(u.fullName) LIKE LOWER(CONCAT('%', CAST(:q AS string), '%')))
          AND (CAST(:district AS string) IS NULL OR LOWER(COALESCE(f.district, '')) LIKE LOWER(CONCAT('%', CAST(:district AS string), '%')))
          AND (CAST(:state AS string) IS NULL OR LOWER(COALESCE(f.state, '')) LIKE LOWER(CONCAT('%', CAST(:state AS string), '%')))
          AND (CAST(:crop AS string) IS NULL OR LOWER(p.name) LIKE LOWER(CONCAT('%', CAST(:crop AS string), '%')))
          AND (:verifiedOnly = false OR f.verificationStatus = :verified)
        """)
    Page<Object[]> findMarketplaceSuppliers(
            @Param("statuses") Collection<SupplyStatus> statuses,
            @Param("today") java.time.LocalDate today,
            @Param("roleStatus") RoleStatus roleStatus,
            @Param("identityStatus") IdentityStatus identityStatus,
            @Param("q") String q,
            @Param("district") String district,
            @Param("state") String state,
            @Param("crop") String crop,
            @Param("verifiedOnly") boolean verifiedOnly,
            @Param("verified") com.kisannexus.common.enums.VerificationStatus verified,
            Pageable pageable
    );

    @Query("SELECT DISTINCT f.id, p.name "
            + "FROM SupplyListing s "
            + "JOIN s.product p "
            + "JOIN s.farmer f "
            + "JOIN f.roleAccount ra "
            + "JOIN ra.user u "
            + "WHERE f.id IN :farmerIds "
            + "AND s.status IN :statuses "
            + "AND s.verificationStatus = com.kisannexus.common.enums.SupplyEvidenceStatus.EVIDENCE_ACCEPTED "
            + "AND s.inspectionStatus <> com.kisannexus.common.enums.InspectionStatus.FAILED "
            + "AND s.availableFrom <= :today "
            + "AND (s.availableUntil IS NULL OR s.availableUntil >= :today) "
            + "AND (s.quantityAvailable - s.quantityReserved) > 0 "
            + "AND p.active = true "
            + "AND ra.roleStatus = :roleStatus "
            + "AND u.identityStatus = :identityStatus "
            + "ORDER BY f.id, p.name")
    List<Object[]> findMarketplaceCropsByFarmerIds(
            @Param("farmerIds") Collection<Long> farmerIds,
            @Param("statuses") Collection<SupplyStatus> statuses,
            @Param("today") java.time.LocalDate today,
            @Param("roleStatus") RoleStatus roleStatus,
            @Param("identityStatus") IdentityStatus identityStatus
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM SupplyListing s WHERE s.id = :id")
    Optional<SupplyListing> findByIdForUpdate(@Param("id") Long id);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
        UPDATE SupplyListing s
        SET s.quantityReserved = s.quantityReserved + :quantity
        WHERE s.id = :id
          AND (s.quantityAvailable - s.quantityReserved) >= :quantity
          AND s.status IN :allowedStatuses
          AND s.verificationStatus = com.kisannexus.common.enums.SupplyEvidenceStatus.EVIDENCE_ACCEPTED
          AND s.inspectionStatus <> com.kisannexus.common.enums.InspectionStatus.FAILED
        """)
    int reserveQuantityIfAvailable(
            @Param("id") Long id,
            @Param("quantity") BigDecimal quantity,
            @Param("allowedStatuses") Collection<SupplyStatus> allowedStatuses
    );
}