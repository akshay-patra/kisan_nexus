package com.kisannexus.farmers;

import com.kisannexus.common.enums.VerificationDocumentType;
import com.kisannexus.common.enums.VerificationOwnerType;
import com.kisannexus.common.enums.VerificationStatus;
import com.kisannexus.common.storage.PrivateStorageService;
import com.kisannexus.farmers.dto.FarmerStage4Dtos.*;
import com.kisannexus.products.Product;
import com.kisannexus.products.ProductRepository;
import com.kisannexus.users.RoleAccount;
import com.kisannexus.users.User;
import com.kisannexus.verification.VerificationDocument;
import com.kisannexus.verification.VerificationDocumentRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;

@Service
public class FarmerStage4Service {

    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    private static final BigDecimal HECTARE_TO_ACRE = new BigDecimal("2.47105");
    private static final BigDecimal GUNTHA_TO_ACRE = new BigDecimal("0.025");

    private static final List<String> DOCUMENT_CATEGORIES = List.of(
            "IDENTITY",
            "FARM",
            "LAND",
            "BANK",
            "CERTIFICATES",
            "OTHER"
    );

    private final FarmerFarmRepository farmRepository;
    private final FarmerCropRepository cropRepository;
    private final CultivationActivityRepository activityRepository;
    private final VerificationDocumentRepository documentRepository;
    private final ProductRepository productRepository;
    private final PrivateStorageService storageService;

    public FarmerStage4Service(
            FarmerFarmRepository farmRepository,
            FarmerCropRepository cropRepository,
            CultivationActivityRepository activityRepository,
            VerificationDocumentRepository documentRepository,
            ProductRepository productRepository,
            PrivateStorageService storageService
    ) {
        this.farmRepository = farmRepository;
        this.cropRepository = cropRepository;
        this.activityRepository = activityRepository;
        this.documentRepository = documentRepository;
        this.productRepository = productRepository;
        this.storageService = storageService;
    }

    // -------------------------------------------------------------------------
    // Profile Completion Calculation (real DB state across all Stage 4 sections)
    // -------------------------------------------------------------------------

    @Transactional(readOnly = true)
    public CompletionResult computeProfileCompletion(Farmer farmer) {
        RoleAccount roleAccount = farmer.getRoleAccount();
        User user = roleAccount.getUser();
        List<FarmerFarm> farms = farmRepository.findByFarmerIdOrderByCreatedAtDesc(farmer.getId());
        List<FarmerCrop> crops = cropRepository.findWithFarmByFarmerIdOrderByCreatedAtDesc(farmer.getId());
        List<VerificationDocument> docs = documentRepository.findByFarmerIdOrderByUploadedAtDesc(farmer.getId());

        List<String> personalMissing = new ArrayList<>();
        int personalDone = 0;
        if (hasText(user.getFullName())) personalDone++;
        else personalMissing.add("fullName");

        String email = hasText(roleAccount.getEmail()) ? roleAccount.getEmail() : user.getEmail();
        if (hasText(email)) personalDone++;
        else personalMissing.add("email");

        if (farmer.getFarmingType() != null) personalDone++;
        else personalMissing.add("farmingType");

        List<String> contactMissing = new ArrayList<>();
        int contactDone = 0;
        if (hasText(farmer.getVillage()) || hasText(farmer.getFarmLocation())) contactDone++;
        else contactMissing.add("villageOrLocation");

        if (hasText(farmer.getDistrict())) contactDone++;
        else contactMissing.add("district");

        if (hasText(farmer.getState())) contactDone++;
        else contactMissing.add("state");

        if (hasText(farmer.getPinCode())) contactDone++;
        else contactMissing.add("pinCode");

        List<String> farmMissing = new ArrayList<>();
        int farmDone = 0;
        if (!farms.isEmpty() || (farmer.getFarmSize() != null && farmer.getFarmSize().compareTo(BigDecimal.ZERO) > 0)) {
            farmDone++;
        } else {
            farmMissing.add("farmRegistration");
        }

        List<String> cropMissing = new ArrayList<>();
        int cropDone = 0;
        if (!crops.isEmpty()) cropDone++;
        else cropMissing.add("cropRecord");

        List<String> docMissing = new ArrayList<>();
        int docDone = 0;
        if (!docs.isEmpty()) docDone++;
        else docMissing.add("verificationDocument");

        List<ProfileSectionCompletion> sections = List.of(
                toSection("personal", personalDone, 3, personalMissing),
                toSection("contact", contactDone, 4, contactMissing),
                toSection("farms", farmDone, 1, farmMissing),
                toSection("crops", cropDone, 1, cropMissing),
                toSection("documents", docDone, 1, docMissing)
        );

        int totalFields = sections.stream().mapToInt(s -> s.totalFields()).sum();
        int totalDone = sections.stream().mapToInt(s -> s.completedFields()).sum();
        int overallPct = totalFields == 0 ? 0 : Math.round((totalDone * 100.0f) / totalFields);

        List<String> allMissing = new ArrayList<>();
        for (ProfileSectionCompletion s : sections) {
            allMissing.addAll(s.missingItems());
        }

        return new CompletionResult(overallPct, allMissing.isEmpty(), allMissing, sections);
    }

    private ProfileSectionCompletion toSection(
            String key,
            int completed,
            int total,
            List<String> missing
    ) {
        int pct = total == 0 ? 100 : Math.round((completed * 100.0f) / total);
        return new ProfileSectionCompletion(key, completed, total, pct, missing.isEmpty(), List.copyOf(missing));
    }

    // -------------------------------------------------------------------------
    // Farms, Land, Location & Infrastructure
    // -------------------------------------------------------------------------

    @Transactional(readOnly = true)
    public FarmListResponse listFarms(Farmer farmer) {
        List<FarmerFarm> farms = farmRepository.findByFarmerIdOrderByCreatedAtDesc(farmer.getId());
        List<FarmItemDto> items = new ArrayList<>(farms.size());

        BigDecimal totalAreaAcres = BigDecimal.ZERO;
        BigDecimal cultivatedAreaAcres = BigDecimal.ZERO;
        BigDecimal ownedAreaAcres = BigDecimal.ZERO;
        BigDecimal leasedAreaAcres = BigDecimal.ZERO;
        BigDecimal sharedAreaAcres = BigDecimal.ZERO;
        int activeCount = 0;
        int irrigatedCount = 0;

        for (FarmerFarm farm : farms) {
            long linkedCrops = cropRepository.countByFarmId(farm.getId());
            items.add(toFarmDto(farm, linkedCrops));

            if ("ACTIVE".equalsIgnoreCase(farm.getRegistrationStatus())) {
                activeCount++;
            }
            if (Boolean.TRUE.equals(farm.getIrrigationAvailable())) {
                irrigatedCount++;
            }

            BigDecimal totalAc = toAcres(farm.getTotalArea(), farm.getAreaUnit());
            BigDecimal cultivatedAc = farm.getCultivatedArea() != null
                    ? toAcres(farm.getCultivatedArea(), farm.getAreaUnit())
                    : BigDecimal.ZERO;

            totalAreaAcres = totalAreaAcres.add(totalAc);
            cultivatedAreaAcres = cultivatedAreaAcres.add(cultivatedAc);

            switch (farm.getOwnershipType()) {
                case "OWNED" -> ownedAreaAcres = ownedAreaAcres.add(totalAc);
                case "LEASED" -> leasedAreaAcres = leasedAreaAcres.add(totalAc);
                case "SHARED_CULTIVATION" -> sharedAreaAcres = sharedAreaAcres.add(totalAc);
                default -> { }
            }
        }

        FarmSummaryMetrics summary = new FarmSummaryMetrics(
                farms.size(),
                activeCount,
                totalAreaAcres.setScale(2, RoundingMode.HALF_UP),
                cultivatedAreaAcres.setScale(2, RoundingMode.HALF_UP),
                ownedAreaAcres.setScale(2, RoundingMode.HALF_UP),
                leasedAreaAcres.setScale(2, RoundingMode.HALF_UP),
                sharedAreaAcres.setScale(2, RoundingMode.HALF_UP),
                irrigatedCount
        );
        return new FarmListResponse(summary, items);
    }

    @Transactional
    public FarmItemDto createFarm(Farmer farmer, FarmUpsertRequest request) {
        String cleanName = request.farmName().trim();
        if (farmRepository.existsByFarmerIdAndFarmNameIgnoreCase(farmer.getId(), cleanName)) {
            throw new IllegalArgumentException("A farm with this name is already registered");
        }
        validateFarmAreas(request.totalArea(), request.cultivatedArea(), request.availableArea());
        validateCoordinates(request.latitude(), request.longitude());

        FarmerFarm farm = new FarmerFarm();
        farm.setFarmer(farmer);
        applyFarmFields(farm, request, cleanName);
        farm = farmRepository.save(farm);
        return toFarmDto(farm, 0L);
    }

    @Transactional
    public FarmItemDto updateFarm(Farmer farmer, Long farmId, FarmUpsertRequest request) {
        FarmerFarm farm = requireOwnedFarm(farmer, farmId);
        String cleanName = request.farmName().trim();
        if (farmRepository.existsByFarmerIdAndFarmNameIgnoreCaseAndIdNot(farmer.getId(), cleanName, farmId)) {
            throw new IllegalArgumentException("Another registered farm already uses this name");
        }
        validateFarmAreas(request.totalArea(), request.cultivatedArea(), request.availableArea());
        validateCoordinates(request.latitude(), request.longitude());

        applyFarmFields(farm, request, cleanName);
        farm = farmRepository.save(farm);
        return toFarmDto(farm, cropRepository.countByFarmId(farm.getId()));
    }

    @Transactional
    public FarmItemDto updateFarmLocation(Farmer farmer, Long farmId, FarmLocationUpdateRequest request) {
        FarmerFarm farm = requireOwnedFarm(farmer, farmId);
        validateCoordinates(request.latitude(), request.longitude());

        if (request.farmAddress() != null) farm.setFarmAddress(trimToNull(request.farmAddress()));
        if (request.village() != null) farm.setVillage(trimToNull(request.village()));
        if (request.taluka() != null) farm.setTaluka(trimToNull(request.taluka()));
        if (request.district() != null) farm.setDistrict(trimToNull(request.district()));
        if (request.state() != null) farm.setState(trimToNull(request.state()));
        if (request.pinCode() != null) farm.setPinCode(trimToNull(request.pinCode()));

        if (request.latitude() != null && request.longitude() != null) {
            farm.setLatitude(request.latitude());
            farm.setLongitude(request.longitude());
            farm.setLocationAccuracyMeters(request.locationAccuracyMeters());
            farm.setLocationUpdatedAt(Instant.now());
        } else if (request.latitude() == null && request.longitude() == null) {
            farm.setLatitude(null);
            farm.setLongitude(null);
            farm.setLocationAccuracyMeters(null);
            farm.setLocationUpdatedAt(null);
        }

        farm = farmRepository.save(farm);
        return toFarmDto(farm, cropRepository.countByFarmId(farm.getId()));
    }

    @Transactional
    public void deleteFarm(Farmer farmer, Long farmId) {
        FarmerFarm farm = requireOwnedFarm(farmer, farmId);
        if (cropRepository.countByFarmId(farmId) > 0) {
            throw new IllegalArgumentException("Reassign or remove linked crops before deleting this farm");
        }
        farmRepository.delete(farm);
    }

    private FarmerFarm requireOwnedFarm(Farmer farmer, Long farmId) {
        return farmRepository.findByIdAndFarmerId(farmId, farmer.getId())
                .orElseThrow(() -> new AccessDeniedException("Farm not found or access denied"));
    }

    private void applyFarmFields(FarmerFarm farm, FarmUpsertRequest req, String cleanName) {
        farm.setFarmName(cleanName);
        farm.setFarmAddress(trimToNull(req.farmAddress()));
        farm.setVillage(trimToNull(req.village()));
        farm.setTaluka(trimToNull(req.taluka()));
        farm.setDistrict(trimToNull(req.district()));
        farm.setState(trimToNull(req.state()));
        farm.setPinCode(trimToNull(req.pinCode()));
        farm.setTotalArea(req.totalArea());
        farm.setCultivatedArea(req.cultivatedArea());
        farm.setAvailableArea(req.availableArea());
        farm.setAreaUnit(hasText(req.areaUnit()) ? req.areaUnit().trim().toUpperCase(Locale.ROOT) : "ACRE");
        farm.setOwnershipType(req.ownershipType().trim().toUpperCase(Locale.ROOT));
        farm.setSurveyNumber(trimToNull(req.surveyNumber()));
        farm.setLeaseDetails(trimToNull(req.leaseDetails()));
        if (req.latitude() != null && req.longitude() != null) {
            farm.setLatitude(req.latitude());
            farm.setLongitude(req.longitude());
            farm.setLocationAccuracyMeters(req.locationAccuracyMeters());
            farm.setLocationUpdatedAt(Instant.now());
        } else {
            farm.setLatitude(null);
            farm.setLongitude(null);
            farm.setLocationAccuracyMeters(null);
        }
        farm.setIrrigationAvailable(Boolean.TRUE.equals(req.irrigationAvailable()));
        farm.setWaterSource(trimToNull(req.waterSource()));
        farm.setIrrigationType(trimToNull(req.irrigationType()));
        farm.setStorageFacilities(trimToNull(req.storageFacilities()));
        farm.setFarmEquipment(trimToNull(req.farmEquipment()));
        farm.setProtectedCultivation(Boolean.TRUE.equals(req.protectedCultivation()));
        farm.setInfrastructureNotes(trimToNull(req.infrastructureNotes()));
        if (hasText(req.registrationStatus())) {
            farm.setRegistrationStatus(req.registrationStatus().trim().toUpperCase(Locale.ROOT));
        }
    }

    private void validateFarmAreas(BigDecimal total, BigDecimal cultivated, BigDecimal available) {
        if (cultivated != null && cultivated.compareTo(total) > 0) {
            throw new IllegalArgumentException("Cultivated area cannot exceed total farm area");
        }
        if (available != null && available.compareTo(total) > 0) {
            throw new IllegalArgumentException("Available area cannot exceed total farm area");
        }
    }

    private void validateCoordinates(BigDecimal lat, BigDecimal lng) {
        if ((lat == null) != (lng == null)) {
            throw new IllegalArgumentException("Provide both latitude and longitude together");
        }
    }

    private BigDecimal toAcres(BigDecimal area, String unit) {
        if (area == null) return BigDecimal.ZERO;
        if ("HECTARE".equalsIgnoreCase(unit)) return area.multiply(HECTARE_TO_ACRE);
        if ("GUNTHA".equalsIgnoreCase(unit)) return area.multiply(GUNTHA_TO_ACRE);
        return area;
    }

    private FarmItemDto toFarmDto(FarmerFarm f, long linkedCropsCount) {
        return new FarmItemDto(
                f.getId(),
                f.getFarmName(),
                f.getFarmAddress(),
                f.getVillage(),
                f.getTaluka(),
                f.getDistrict(),
                f.getState(),
                f.getPinCode(),
                f.getTotalArea(),
                f.getCultivatedArea(),
                f.getAvailableArea(),
                f.getAreaUnit(),
                f.getOwnershipType(),
                f.getSurveyNumber(),
                f.getLeaseDetails(),
                f.getLatitude(),
                f.getLongitude(),
                f.getLocationAccuracyMeters(),
                f.getLocationUpdatedAt(),
                Boolean.TRUE.equals(f.getIrrigationAvailable()),
                f.getWaterSource(),
                f.getIrrigationType(),
                f.getStorageFacilities(),
                f.getFarmEquipment(),
                Boolean.TRUE.equals(f.getProtectedCultivation()),
                f.getInfrastructureNotes(),
                f.getRegistrationStatus(),
                linkedCropsCount,
                f.getCreatedAt(),
                f.getUpdatedAt()
        );
    }

    // -------------------------------------------------------------------------
    // Crops, Cultivation Activities & Harvest Info
    // -------------------------------------------------------------------------

    @Transactional(readOnly = true)
    public FarmerCropListResponse listCrops(Farmer farmer) {
        List<FarmerCrop> crops = cropRepository.findWithFarmByFarmerIdOrderByCreatedAtDesc(farmer.getId());
        List<FarmerCropDto> cropDtos = new ArrayList<>(crops.size());
        LocalDate today = LocalDate.now(IST);
        LocalDate horizon = today.plusDays(30);

        int activeCount = 0;
        int plannedCount = 0;
        int harvestedCount = 0;
        int upcomingHarvests = 0;

        for (FarmerCrop c : crops) {
            List<CultivationActivityDto> activities = activityRepository
                    .findByFarmerCropIdOrderByActivityDateDescCreatedAtDesc(c.getId())
                    .stream()
                    .map(this::toActivityDto)
                    .toList();
            cropDtos.add(toCropDto(c, activities));

            if ("ACTIVE".equalsIgnoreCase(c.getCropStatus())) activeCount++;
            else if ("PLANNED".equalsIgnoreCase(c.getCropStatus())) plannedCount++;
            else if ("HARVESTED".equalsIgnoreCase(c.getCropStatus())
                    || "COMPLETED".equalsIgnoreCase(c.getCropStatus())) {
                harvestedCount++;
            }

            if ("ACTIVE".equalsIgnoreCase(c.getCropStatus())
                    && c.getExpectedHarvestDate() != null
                    && !c.getExpectedHarvestDate().isBefore(today)
                    && !c.getExpectedHarvestDate().isAfter(horizon)) {
                upcomingHarvests++;
            }
        }

        List<ProductCatalogOption> productOptions = productRepository.findAll().stream()
                .filter(p -> Boolean.TRUE.equals(p.getActive()))
                .sorted(Comparator.comparing(p -> p.getName(), String.CASE_INSENSITIVE_ORDER))
                .map(p -> new ProductCatalogOption(p.getId(), p.getName(), p.getCategory()))
                .toList();

        CropSummaryMetrics summary = new CropSummaryMetrics(
                crops.size(),
                activeCount,
                plannedCount,
                harvestedCount,
                upcomingHarvests
        );
        return new FarmerCropListResponse(summary, cropDtos, productOptions);
    }

    @Transactional
    public FarmerCropDto createCrop(Farmer farmer, CropUpsertRequest request) {
        validateCropDates(request.sowingDate(), request.expectedHarvestDate(), request.actualHarvestDate());

        FarmerFarm farm = request.farmId() != null ? requireOwnedFarm(farmer, request.farmId()) : null;
        Product product = resolveOptionalProduct(request.productId(), request.cropName());

        FarmerCrop crop = new FarmerCrop();
        crop.setFarmer(farmer);
        applyCropFields(crop, request, farm, product);
        crop = cropRepository.save(crop);

        if (crop.getSowingDate() != null && !"PLANNED".equalsIgnoreCase(crop.getCropStatus())) {
            CultivationActivity initial = new CultivationActivity();
            initial.setFarmerCrop(crop);
            initial.setActivityDate(crop.getSowingDate());
            initial.setActivityType("SOWING");
            initial.setGrowthStage(crop.getGrowthStage());
            initial.setDescription("Crop sowing date recorded");
            activityRepository.save(initial);
        }

        List<CultivationActivityDto> activities = activityRepository
                .findByFarmerCropIdOrderByActivityDateDescCreatedAtDesc(crop.getId())
                .stream()
                .map(this::toActivityDto)
                .toList();
        return toCropDto(crop, activities);
    }

    @Transactional
    public FarmerCropDto updateCrop(Farmer farmer, Long cropId, CropUpsertRequest request) {
        FarmerCrop crop = requireOwnedCrop(farmer, cropId);
        validateCropDates(request.sowingDate(), request.expectedHarvestDate(), request.actualHarvestDate());

        FarmerFarm farm = request.farmId() != null ? requireOwnedFarm(farmer, request.farmId()) : null;
        Product product = resolveOptionalProduct(request.productId(), request.cropName());

        applyCropFields(crop, request, farm, product);
        crop = cropRepository.save(crop);

        List<CultivationActivityDto> activities = activityRepository
                .findByFarmerCropIdOrderByActivityDateDescCreatedAtDesc(crop.getId())
                .stream()
                .map(this::toActivityDto)
                .toList();
        return toCropDto(crop, activities);
    }

    @Transactional
    public CultivationActivityDto addCultivationActivity(
            Farmer farmer,
            Long cropId,
            CultivationActivityRequest request
    ) {
        FarmerCrop crop = requireOwnedCrop(farmer, cropId);
        if (crop.getSowingDate() != null && request.activityDate().isBefore(crop.getSowingDate())) {
            throw new IllegalArgumentException("Activity date cannot be earlier than the recorded sowing date");
        }

        CultivationActivity activity = new CultivationActivity();
        activity.setFarmerCrop(crop);
        activity.setActivityDate(request.activityDate());
        activity.setActivityType(request.activityType().trim().toUpperCase(Locale.ROOT));
        activity.setGrowthStage(hasText(request.growthStage()) ? request.growthStage().trim().toUpperCase(Locale.ROOT) : crop.getGrowthStage());
        activity.setDescription(request.description().trim());
        activity = activityRepository.save(activity);

        if (hasText(request.growthStage())) {
            crop.setGrowthStage(request.growthStage().trim().toUpperCase(Locale.ROOT));
            cropRepository.save(crop);
        }

        return toActivityDto(activity);
    }

    @Transactional
    public void deleteCrop(Farmer farmer, Long cropId) {
        FarmerCrop crop = requireOwnedCrop(farmer, cropId);
        activityRepository.deleteByFarmerCropId(cropId);
        cropRepository.delete(crop);
    }

    private FarmerCrop requireOwnedCrop(Farmer farmer, Long cropId) {
        return cropRepository.findWithFarmByIdAndFarmerId(cropId, farmer.getId())
                .orElseThrow(() -> new AccessDeniedException("Crop record not found or access denied"));
    }

    private Product resolveOptionalProduct(Long productId, String cropName) {
        if (productId != null) {
            return productRepository.findById(productId)
                    .orElseThrow(() -> new IllegalArgumentException("Selected product does not exist"));
        }
        return productRepository.findByNameIgnoreCase(cropName.trim()).orElse(null);
    }

    private void applyCropFields(
            FarmerCrop crop,
            CropUpsertRequest req,
            FarmerFarm farm,
            Product product
    ) {
        crop.setFarm(farm);
        crop.setProduct(product);
        crop.setCropName(req.cropName().trim());
        crop.setCropVariety(trimToNull(req.cropVariety()));
        crop.setPlotReference(trimToNull(req.plotReference()));
        crop.setSeason(req.season().trim().toUpperCase(Locale.ROOT));
        crop.setCultivatedArea(req.cultivatedArea());
        crop.setAreaUnit(hasText(req.areaUnit()) ? req.areaUnit().trim().toUpperCase(Locale.ROOT) : "ACRE");
        crop.setSowingDate(req.sowingDate());
        crop.setExpectedHarvestDate(req.expectedHarvestDate());
        crop.setActualHarvestDate(req.actualHarvestDate());
        crop.setGrowthStage(hasText(req.growthStage()) ? req.growthStage().trim().toUpperCase(Locale.ROOT) : "PLANNED");
        crop.setCropStatus(hasText(req.cropStatus()) ? req.cropStatus().trim().toUpperCase(Locale.ROOT) : "PLANNED");
        crop.setIrrigationMethod(trimToNull(req.irrigationMethod()));
        crop.setHarvestedQuantity(req.harvestedQuantity());
        crop.setHarvestQuantityUnit(req.harvestQuantityUnit());
        crop.setHarvestStatus(hasText(req.harvestStatus()) ? req.harvestStatus().trim().toUpperCase(Locale.ROOT) : "PENDING");
        crop.setFertilizerNotes(trimToNull(req.fertilizerNotes()));
        crop.setPestDiseaseNotes(trimToNull(req.pestDiseaseNotes()));
        crop.setNotes(trimToNull(req.notes()));
    }

    private void validateCropDates(LocalDate sowing, LocalDate expectedHarvest, LocalDate actualHarvest) {
        if (sowing != null && expectedHarvest != null && expectedHarvest.isBefore(sowing)) {
            throw new IllegalArgumentException("Expected harvest date cannot be earlier than sowing date");
        }
        if (sowing != null && actualHarvest != null && actualHarvest.isBefore(sowing)) {
            throw new IllegalArgumentException("Actual harvest date cannot be earlier than sowing date");
        }
    }

    private CultivationActivityDto toActivityDto(CultivationActivity a) {
        return new CultivationActivityDto(
                a.getId(),
                a.getActivityDate(),
                a.getActivityType(),
                a.getGrowthStage(),
                a.getDescription(),
                a.getCreatedAt()
        );
    }

    private FarmerCropDto toCropDto(FarmerCrop c, List<CultivationActivityDto> activities) {
        return new FarmerCropDto(
                c.getId(),
                c.getFarm() != null ? c.getFarm().getId() : null,
                c.getFarm() != null ? c.getFarm().getFarmName() : null,
                c.getProduct() != null ? c.getProduct().getId() : null,
                c.getCropName(),
                c.getCropVariety(),
                c.getPlotReference(),
                c.getSeason(),
                c.getCultivatedArea(),
                c.getAreaUnit(),
                c.getSowingDate(),
                c.getExpectedHarvestDate(),
                c.getActualHarvestDate(),
                c.getGrowthStage(),
                c.getCropStatus(),
                c.getIrrigationMethod(),
                c.getHarvestedQuantity(),
                c.getHarvestQuantityUnit(),
                c.getHarvestStatus(),
                c.getFertilizerNotes(),
                c.getPestDiseaseNotes(),
                c.getNotes(),
                activities,
                c.getCreatedAt(),
                c.getUpdatedAt()
        );
    }

    // -------------------------------------------------------------------------
    // Verification Document Management (Private storage + Strict Owner ACL)
    // -------------------------------------------------------------------------

    @Transactional(readOnly = true)
    public FarmerDocumentListResponse listDocuments(Farmer farmer) {
        List<VerificationDocument> docs = documentRepository.findByFarmerIdOrderByUploadedAtDesc(farmer.getId());
        Map<Long, String> farmNames = new HashMap<>();
        for (FarmerFarm f : farmRepository.findByFarmerIdOrderByCreatedAtDesc(farmer.getId())) {
            farmNames.put(f.getId(), f.getFarmName());
        }

        LocalDate today = LocalDate.now(IST);
        List<FarmerDocumentDto> dtos = docs.stream()
                .map(d -> toDocumentDto(d, d.getFarmId() != null ? farmNames.get(d.getFarmId()) : null, today))
                .toList();

        List<DocumentCategoryStatus> categorySummary = new ArrayList<>();
        for (String cat : DOCUMENT_CATEGORIES) {
            List<FarmerDocumentDto> catDocs = dtos.stream()
                    .filter(d -> cat.equals(d.documentCategory()))
                    .toList();
            String status = deriveCategorySummaryStatus(catDocs);
            categorySummary.add(new DocumentCategoryStatus(cat, catDocs.size(), status));
        }

        return new FarmerDocumentListResponse(categorySummary, dtos);
    }

    @Transactional
    public FarmerDocumentDto uploadDocument(
            Farmer farmer,
            VerificationDocumentType documentType,
            String documentCategory,
            String documentName,
            LocalDate expiryDate,
            Long farmId,
            MultipartFile file
    ) {
        String normalizedCategory = normalizeDocumentCategory(documentCategory, documentType);
        String cleanDocName = hasText(documentName) ? documentName.trim() : documentType.name();
        if (cleanDocName.length() > 180) {
            throw new IllegalArgumentException("Document name must not exceed 180 characters");
        }
        String linkedFarmName = null;
        if (farmId != null) {
            linkedFarmName = requireOwnedFarm(farmer, farmId).getFarmName();
        }

        PrivateStorageService.StoredFileResult stored = storageService.storeDocument(
                file,
                "farmer-" + farmer.getId() + "/docs"
        );

        VerificationDocument doc = new VerificationDocument();
        doc.setOwnerType(VerificationOwnerType.FARMER);
        doc.setFarmer(farmer);
        doc.setRoleAccount(farmer.getRoleAccount());
        doc.setDocumentType(documentType);
        doc.setDocumentCategory(normalizedCategory);
        doc.setDocumentName(cleanDocName);
        doc.setStorageKey(stored.storageKey());
        doc.setOriginalFileName(stored.originalFileName());
        doc.setContentType(stored.contentType());
        doc.setFileSizeBytes(stored.fileSizeBytes());
        doc.setExpiryDate(expiryDate);
        doc.setFarmId(farmId);
        // Never mark a document verified immediately after upload.
        doc.setReviewStatus(VerificationStatus.PENDING);
        doc = documentRepository.save(doc);

        return toDocumentDto(doc, linkedFarmName, LocalDate.now(IST));
    }

    @Transactional
    public FarmerDocumentDto replaceDocument(
            Farmer farmer,
            Long docId,
            String documentName,
            LocalDate expiryDate,
            MultipartFile file
    ) {
        VerificationDocument doc = requireOwnedDocument(farmer, docId);
        String oldStorageKey = doc.getStorageKey();

        PrivateStorageService.StoredFileResult stored = storageService.storeDocument(
                file,
                "farmer-" + farmer.getId() + "/docs"
        );

        doc.setStorageKey(stored.storageKey());
        doc.setOriginalFileName(stored.originalFileName());
        doc.setContentType(stored.contentType());
        doc.setFileSizeBytes(stored.fileSizeBytes());
        if (hasText(documentName)) {
            doc.setDocumentName(documentName.trim());
        }
        if (expiryDate != null) {
            doc.setExpiryDate(expiryDate);
        }
        // Reset verification decisions so replacement goes back through authorized review.
        doc.setReviewStatus(VerificationStatus.PENDING);
        doc.setReviewedAt(null);
        doc.setReviewedByUser(null);
        doc.setRejectionReason(null);
        doc = documentRepository.save(doc);

        if (oldStorageKey != null && !oldStorageKey.equals(stored.storageKey())) {
            storageService.deleteIfExists(oldStorageKey);
        }

        String farmName = doc.getFarmId() != null
                ? farmRepository.findByIdAndFarmerId(doc.getFarmId(), farmer.getId()).map(f -> f.getFarmName()).orElse(null)
                : null;
        return toDocumentDto(doc, farmName, LocalDate.now(IST));
    }

    @Transactional(readOnly = true)
    public DocumentBinaryPayload loadDocumentFile(Farmer farmer, Long docId) {
        VerificationDocument doc = requireOwnedDocument(farmer, docId);
        byte[] bytes = storageService.loadFileBytes(doc.getStorageKey());
        String contentType = hasText(doc.getContentType()) ? doc.getContentType() : "application/octet-stream";
        String filename = hasText(doc.getOriginalFileName()) ? doc.getOriginalFileName() : "document-" + doc.getId();
        return new DocumentBinaryPayload(bytes, contentType, filename);
    }

    @Transactional
    public void deleteDocument(Farmer farmer, Long docId) {
        VerificationDocument doc = requireOwnedDocument(farmer, docId);
        String key = doc.getStorageKey();
        documentRepository.delete(doc);
        storageService.deleteIfExists(key);
    }

    private VerificationDocument requireOwnedDocument(Farmer farmer, Long docId) {
        return documentRepository.findByIdAndFarmerId(docId, farmer.getId())
                .orElseThrow(() -> new AccessDeniedException("Document not found or access denied"));
    }

    private String normalizeDocumentCategory(String rawCategory, VerificationDocumentType type) {
        if (hasText(rawCategory)) {
            String upper = rawCategory.trim().toUpperCase(Locale.ROOT);
            if (DOCUMENT_CATEGORIES.contains(upper)) {
                return upper;
            }
        }
        return switch (type) {
            case AADHAAR, PAN -> "IDENTITY";
            case LAND_RECORD, LEASE_AGREEMENT -> "LAND";
            case FARM_DOCUMENT, FPO_REGISTRATION_CERT -> "FARM";
            case BANK_PROOF -> "BANK";
            case CERTIFICATE, FSSAI_LICENSE, GST_CERT, INCORPORATION_CERT, UDYAM_REGISTRATION -> "CERTIFICATES";
            case OTHER -> "OTHER";
        };
    }

    private String deriveCategorySummaryStatus(List<FarmerDocumentDto> docs) {
        if (docs.isEmpty()) return "NOT_SUBMITTED";
        if (docs.stream().anyMatch(d -> "VERIFIED".equals(d.effectiveStatus()))) return "VERIFIED";
        if (docs.stream().anyMatch(d -> "UNDER_REVIEW".equals(d.effectiveStatus()))) return "UNDER_REVIEW";
        if (docs.stream().anyMatch(d -> "PENDING".equals(d.effectiveStatus()))) return "SUBMITTED";
        if (docs.stream().anyMatch(d -> "RESUBMISSION_REQUIRED".equals(d.effectiveStatus()))) return "RESUBMISSION_REQUIRED";
        if (docs.stream().anyMatch(d -> "REJECTED".equals(d.effectiveStatus()))) return "REJECTED";
        if (docs.stream().anyMatch(d -> d.expired())) return "EXPIRED";
        return "SUBMITTED";
    }

    private FarmerDocumentDto toDocumentDto(VerificationDocument d, String farmName, LocalDate today) {
        boolean expired = d.getExpiryDate() != null && d.getExpiryDate().isBefore(today);
        String effectiveStatus = expired ? "EXPIRED" : d.getReviewStatus().name();
        String category = normalizeDocumentCategory(d.getDocumentCategory(), d.getDocumentType());
        String name = hasText(d.getDocumentName()) ? d.getDocumentName() : d.getDocumentType().name();
        return new FarmerDocumentDto(
                d.getId(),
                d.getDocumentType(),
                category,
                name,
                d.getOriginalFileName(),
                d.getContentType(),
                d.getFileSizeBytes(),
                d.getExpiryDate(),
                expired,
                d.getFarmId(),
                farmName,
                d.getReviewStatus(),
                effectiveStatus,
                d.getRejectionReason(),
                d.getReviewedAt(),
                d.getUploadedAt(),
                d.getUpdatedAt(),
                d.getReplacedById(),
                "/api/farmer/documents/" + d.getId() + "/file"
        );
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private String trimToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    public record CompletionResult(
            int overallPct,
            boolean completed,
            List<String> missingItems,
            List<ProfileSectionCompletion> sections
    ) {
    }

    public record DocumentBinaryPayload(
            byte[] bytes,
            String contentType,
            String filename
    ) {
    }
}
