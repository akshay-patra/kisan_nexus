package com.kisannexus.supply;

import com.kisannexus.audit.AuditLog;
import com.kisannexus.audit.AuditLogRepository;
import com.kisannexus.authorization.DomainIdentityResolver;
import com.kisannexus.common.enums.*;
import com.kisannexus.common.storage.PrivateStorageService;
import com.kisannexus.farmers.*;
import com.kisannexus.products.Product;
import com.kisannexus.products.ProductRepository;
import com.kisannexus.security.AuthenticatedPrincipal;
import com.kisannexus.supply.dto.SupplyStage5Dtos.*;
import com.kisannexus.users.UserRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
public class SupplyStage5Service {

    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final long CAPTURE_SESSION_TTL_MINUTES = 15L;
    private static final int MAX_IMAGES_PER_LISTING = 8;

    private static final Set<SupplyStatus> FARMER_TERMINAL_PROTECTED = EnumSet.of(
            SupplyStatus.SOLD,
            SupplyStatus.RESERVED
    );

    private final SupplyRepository supplyRepository;
    private final SupplyListingImageRepository imageRepository;
    private final CaptureSessionRepository captureSessionRepository;
    private final LocationEvidenceRepository locationEvidenceRepository;
    private final SupplyStatusHistoryRepository statusHistoryRepository;
    private final QualityInspectionRepository inspectionRepository;
    private final FarmerFarmRepository farmRepository;
    private final FarmerCropRepository cropRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final AuditLogRepository auditLogRepository;
    private final DomainIdentityResolver domainIdentityResolver;
    private final PrivateStorageService storageService;

    public SupplyStage5Service(
            SupplyRepository supplyRepository,
            SupplyListingImageRepository imageRepository,
            CaptureSessionRepository captureSessionRepository,
            LocationEvidenceRepository locationEvidenceRepository,
            SupplyStatusHistoryRepository statusHistoryRepository,
            QualityInspectionRepository inspectionRepository,
            FarmerFarmRepository farmRepository,
            FarmerCropRepository cropRepository,
            ProductRepository productRepository,
            UserRepository userRepository,
            AuditLogRepository auditLogRepository,
            DomainIdentityResolver domainIdentityResolver,
            PrivateStorageService storageService
    ) {
        this.supplyRepository = supplyRepository;
        this.imageRepository = imageRepository;
        this.captureSessionRepository = captureSessionRepository;
        this.locationEvidenceRepository = locationEvidenceRepository;
        this.statusHistoryRepository = statusHistoryRepository;
        this.inspectionRepository = inspectionRepository;
        this.farmRepository = farmRepository;
        this.cropRepository = cropRepository;
        this.productRepository = productRepository;
        this.userRepository = userRepository;
        this.auditLogRepository = auditLogRepository;
        this.domainIdentityResolver = domainIdentityResolver;
        this.storageService = storageService;
    }

    // -------------------------------------------------------------------------
    // My Supplies Overview, List, Detail
    // -------------------------------------------------------------------------

    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('supply:read:own')")
    public FarmerSupplyPortalListResponse listSuppliesOverview(AuthenticatedPrincipal principal) {
        Farmer farmer = domainIdentityResolver.requireActiveFarmer(principal);
        List<SupplyListing> listings = supplyRepository.findWithProductByFarmerIdOrderByCreatedAtDesc(farmer.getId());
        LocalDate today = LocalDate.now(IST);

        int active = 0, draft = 0, pendingVerif = 0, paused = 0, partial = 0, sold = 0, rejected = 0, expired = 0;
        List<SupplyDetailDto> dtos = new ArrayList<>(listings.size());

        for (SupplyListing s : listings) {
            boolean isExp = isExpired(s, today);
            if (isExp) {
                expired++;
            } else {
                switch (s.getStatus()) {
                    case AVAILABLE, RESERVED -> active++;
                    case DRAFT -> draft++;
                    case PENDING_VERIFICATION -> pendingVerif++;
                    case PAUSED -> paused++;
                    case PARTIALLY_ALLOCATED -> partial++;
                    case SOLD -> sold++;
                    case REJECTED -> rejected++;
                    case EXPIRED -> expired++;
                    case CANCELLED -> { }
                }
            }
            dtos.add(toDetailDto(s, farmer, today));
        }

        List<StatusHistoryDto> recentActivity = statusHistoryRepository
                .findBySupplyListingFarmerIdOrderByChangedAtDesc(farmer.getId())
                .stream()
                .limit(20)
                .map(this::toHistoryDto)
                .toList();

        SupplyOverviewSummary summary = new SupplyOverviewSummary(
                listings.size(),
                active,
                draft,
                pendingVerif,
                paused,
                partial,
                sold,
                rejected,
                expired
        );
        return new FarmerSupplyPortalListResponse(summary, dtos, recentActivity);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('supply:read:own') and @supplyGuard.isOwner(#listingId, principal)")
    public SupplyDetailDto getSupplyDetail(AuthenticatedPrincipal principal, Long listingId) {
        Farmer farmer = domainIdentityResolver.requireActiveFarmer(principal);
        SupplyListing listing = requireOwnedSupply(listingId, farmer);
        return toDetailDto(listing, farmer, LocalDate.now(IST));
    }

    // -------------------------------------------------------------------------
    // Multi-Step Add Supply & Edit Supply
    // -------------------------------------------------------------------------

    @Transactional
    @PreAuthorize("hasAuthority('supply:create')")
    public SupplyDetailDto createSupply(AuthenticatedPrincipal principal, SupplyStage5CreateRequest request) {
        Farmer farmer = domainIdentityResolver.requireActiveFarmer(principal);
        validateSupplyDates(request.harvestDate(), request.availableFrom(), request.availableUntil());

        FarmerCrop crop = request.cropId() != null
                ? cropRepository.findWithFarmByIdAndFarmerId(request.cropId(), farmer.getId())
                        .orElseThrow(() -> new AccessDeniedException("Crop record not found or access denied"))
                : null;

        FarmerFarm farm = null;
        if (request.farmId() != null) {
            farm = farmRepository.findByIdAndFarmerId(request.farmId(), farmer.getId())
                    .orElseThrow(() -> new AccessDeniedException("Farm not found or access denied"));
        } else if (crop != null && crop.getFarm() != null) {
            farm = crop.getFarm();
        }

        Product product = resolveProduct(request.productId(), request.productName(), crop);

        SupplyListing listing = new SupplyListing();
        listing.setFarmer(farmer);
        listing.setFarm(farm);
        listing.setCrop(crop);
        listing.setProduct(product);
        listing.setCropVariety(trimToNull(request.cropVariety()) != null
                ? trimToNull(request.cropVariety())
                : (crop != null ? crop.getCropVariety() : null));
        listing.setPlotReference(trimToNull(request.plotReference()) != null
                ? trimToNull(request.plotReference())
                : (crop != null ? crop.getPlotReference() : null));
        listing.setQuantityAvailable(request.quantityAvailable());
        listing.setQuantityReserved(BigDecimal.ZERO);
        listing.setUnit(request.unit());
        listing.setExpectedPricePerUnit(request.expectedPricePerUnit());
        listing.setCurrency(hasText(request.currency()) ? request.currency().trim().toUpperCase(Locale.ROOT) : "INR");
        listing.setQuality(request.quality());
        listing.setLocation(resolveReadableLocation(request.location(), farm, farmer));
        listing.setPackagingDetails(trimToNull(request.packagingDetails()));
        listing.setDescription(trimToNull(request.description()));
        listing.setHarvestDate(request.harvestDate() != null
                ? request.harvestDate()
                : (crop != null ? (crop.getActualHarvestDate() != null ? crop.getActualHarvestDate() : crop.getExpectedHarvestDate()) : null));
        listing.setAvailableFrom(request.availableFrom() != null ? request.availableFrom() : LocalDate.now(IST));
        listing.setAvailableUntil(request.availableUntil());
        listing.setStatus(request.saveAsDraft() ? SupplyStatus.DRAFT : SupplyStatus.PENDING_VERIFICATION);
        listing.setVerificationStatus(SupplyEvidenceStatus.NOT_SUBMITTED);
        listing.setInspectionStatus(InspectionStatus.NOT_INSPECTED);
        listing = supplyRepository.save(listing);

        recordHistory(listing, principal.userId(), null, listing.getStatus().name(),
                request.saveAsDraft() ? "Saved as draft supply listing" : "Supply created awaiting verification evidence");
        recordAudit(principal.userId(), "SUPPLY_CREATE", listing.getId(),
                "{\"status\":\"" + listing.getStatus().name() + "\"}");

        return toDetailDto(listing, farmer, LocalDate.now(IST));
    }

    @Transactional
    @PreAuthorize("hasAuthority('supply:update:own') and @supplyGuard.isOwner(#listingId, principal)")
    public SupplyDetailDto updateSupply(
            AuthenticatedPrincipal principal,
            Long listingId,
            SupplyStage5UpdateRequest request
    ) {
        Farmer farmer = domainIdentityResolver.requireActiveFarmer(principal);
        SupplyListing listing = requireOwnedSupply(listingId, farmer);

        LocalDate nextHarvest = request.harvestDate() != null ? request.harvestDate() : listing.getHarvestDate();
        LocalDate nextFrom = request.availableFrom() != null ? request.availableFrom() : listing.getAvailableFrom();
        LocalDate nextUntil = request.availableUntil() != null ? request.availableUntil() : listing.getAvailableUntil();
        validateSupplyDates(nextHarvest, nextFrom, nextUntil);

        boolean hasActiveReservations = listing.getQuantityReserved() != null
                && listing.getQuantityReserved().compareTo(BigDecimal.ZERO) > 0;
        boolean materialSpecChanged = false;

        if (request.farmId() != null) {
            FarmerFarm farm = farmRepository.findByIdAndFarmerId(request.farmId(), farmer.getId())
                    .orElseThrow(() -> new AccessDeniedException("Farm not found or access denied"));
            listing.setFarm(farm);
        }
        if (request.cropId() != null) {
            FarmerCrop crop = cropRepository.findWithFarmByIdAndFarmerId(request.cropId(), farmer.getId())
                    .orElseThrow(() -> new AccessDeniedException("Crop record not found or access denied"));
            listing.setCrop(crop);
        }
        if (request.cropVariety() != null) listing.setCropVariety(trimToNull(request.cropVariety()));
        if (request.plotReference() != null) listing.setPlotReference(trimToNull(request.plotReference()));

        if (request.quantityAvailable() != null) {
            if (request.quantityAvailable().compareTo(listing.getQuantityReserved()) < 0) {
                throw new IllegalArgumentException("Available quantity cannot be less than reserved quantity");
            }
            if (listing.getQuantityAvailable().compareTo(request.quantityAvailable()) != 0) {
                materialSpecChanged = true;
            }
            listing.setQuantityAvailable(request.quantityAvailable());
        }
        if (request.unit() != null) {
            if (hasActiveReservations && listing.getUnit() != request.unit()) {
                throw new IllegalStateException("Cannot change supply unit while stock is reserved");
            }
            if (listing.getUnit() != request.unit()) materialSpecChanged = true;
            listing.setUnit(request.unit());
        }
        if (request.expectedPricePerUnit() != null) {
            if (hasActiveReservations && listing.getExpectedPricePerUnit().compareTo(request.expectedPricePerUnit()) != 0) {
                throw new IllegalStateException("Cannot change expected price while supply has active reservations");
            }
            if (listing.getExpectedPricePerUnit().compareTo(request.expectedPricePerUnit()) != 0) {
                materialSpecChanged = true;
            }
            listing.setExpectedPricePerUnit(request.expectedPricePerUnit());
        }
        if (request.quality() != null) {
            if (hasActiveReservations && listing.getQuality() != request.quality()) {
                throw new IllegalStateException("Cannot change quality grade while supply has active reservations");
            }
            if (listing.getQuality() != request.quality()) materialSpecChanged = true;
            listing.setQuality(request.quality());
        }
        if (request.location() != null) listing.setLocation(trimToNull(request.location()));
        if (request.packagingDetails() != null) listing.setPackagingDetails(trimToNull(request.packagingDetails()));
        if (request.description() != null) listing.setDescription(trimToNull(request.description()));
        listing.setHarvestDate(nextHarvest);
        listing.setAvailableFrom(nextFrom);
        listing.setAvailableUntil(nextUntil);

        if (materialSpecChanged && listing.getVerificationStatus() == SupplyEvidenceStatus.EVIDENCE_ACCEPTED) {
            listing.setVerificationStatus(SupplyEvidenceStatus.UNDER_REVIEW);
            listing.setVerifiedAt(null);
            listing.setEvidenceRemarks("Supply specifications updated; re-verification review pending.");
            if (listing.getStatus() == SupplyStatus.AVAILABLE || listing.getStatus() == SupplyStatus.PAUSED) {
                String prevStatus = listing.getStatus().name();
                listing.setStatus(SupplyStatus.PENDING_VERIFICATION);
                recordHistory(listing, principal.userId(), prevStatus, SupplyStatus.PENDING_VERIFICATION.name(),
                        "Re-verification required after supply specification update");
            }
        }

        listing = supplyRepository.save(listing);
        recordAudit(principal.userId(), "SUPPLY_UPDATE", listing.getId(),
                "{\"materialSpecChanged\":" + materialSpecChanged + "}");

        return toDetailDto(listing, farmer, LocalDate.now(IST));
    }

    @Transactional
    @PreAuthorize("hasAuthority('supply:update:own') and @supplyGuard.isOwner(#listingId, principal)")
    public SupplyDetailDto transitionStatus(
            AuthenticatedPrincipal principal,
            Long listingId,
            SupplyStatusTransitionRequest request
    ) {
        Farmer farmer = domainIdentityResolver.requireActiveFarmer(principal);
        SupplyListing listing = requireOwnedSupply(listingId, farmer);
        SupplyStatus current = listing.getStatus();
        SupplyStatus target = request.targetStatus();

        if (current == target) {
            return toDetailDto(listing, farmer, LocalDate.now(IST));
        }
        if (FARMER_TERMINAL_PROTECTED.contains(current)) {
            throw new IllegalStateException("Cannot change status of a reserved or sold listing manually");
        }
        if (!isPermittedFarmerTransition(current, target)) {
            throw new IllegalArgumentException(
                    "Invalid status transition from " + current.name() + " to " + target.name());
        }
        if (target == SupplyStatus.AVAILABLE) {
            if (listing.getVerificationStatus() != SupplyEvidenceStatus.EVIDENCE_ACCEPTED
                    || listing.getVerifiedAt() == null) {
                throw new IllegalStateException(
                        "Supply listing cannot transition to AVAILABLE without accepted Admin verification");
            }
            if (listing.getInspectionStatus() == InspectionStatus.FAILED) {
                throw new IllegalStateException(
                        "Supply listing failed quality inspection and cannot become AVAILABLE");
            }
            if (isExpired(listing, LocalDate.now(IST))) {
                throw new IllegalStateException(
                        "Expired supply listing cannot be resumed as AVAILABLE");
            }
            if (listing.getUnreservedQuantity().compareTo(BigDecimal.ZERO) <= 0) {
                throw new IllegalStateException(
                        "Supply listing has no remaining available quantity");
            }
            validateSupplyDates(listing.getHarvestDate(), listing.getAvailableFrom(), listing.getAvailableUntil());
        }

        listing.setStatus(target);
        listing = supplyRepository.save(listing);

        recordHistory(listing, principal.userId(), current.name(), target.name(),
                hasText(request.reason()) ? request.reason().trim() : "Status updated by farmer");
        recordAudit(principal.userId(), "SUPPLY_STATUS_CHANGE", listing.getId(),
                "{\"from\":\"" + current.name() + "\",\"to\":\"" + target.name() + "\"}");

        return toDetailDto(listing, farmer, LocalDate.now(IST));
    }

    @Transactional
    @PreAuthorize("hasAuthority('supply:delete:own') and @supplyGuard.isOwner(#listingId, principal)")
    public void deleteSupply(AuthenticatedPrincipal principal, Long listingId) {
        Farmer farmer = domainIdentityResolver.requireActiveFarmer(principal);
        SupplyListing listing = requireOwnedSupply(listingId, farmer);
        if (listing.getQuantityReserved() != null && listing.getQuantityReserved().compareTo(BigDecimal.ZERO) > 0) {
            throw new IllegalStateException("Cannot delete supply listing with active reservations");
        }
        List<SupplyListingImage> images = imageRepository.findByListingIdOrderBySortOrderAsc(listing.getId());
        for (CaptureSession session : captureSessionRepository.findBySupplyListingIdOrderByCreatedAtDesc(listing.getId())) {
            session.setSupplyListing(null);
            captureSessionRepository.save(session);
        }
        inspectionRepository.deleteAll(inspectionRepository.findBySupplyListingIdOrderByCreatedAtDesc(listing.getId()));
        statusHistoryRepository.deleteAll(statusHistoryRepository.findBySupplyListingIdOrderByChangedAtDesc(listing.getId()));
        locationEvidenceRepository.deleteAll(locationEvidenceRepository.findBySupplyListingIdOrderByServerReceivedAtDesc(listing.getId()));
        imageRepository.deleteAll(images);
        supplyRepository.delete(listing);
        supplyRepository.flush();
        for (SupplyListingImage img : images) {
            storageService.deleteIfExists(img.getStorageKey());
        }
    }

    // -------------------------------------------------------------------------
    // Backend-Issued Capture Sessions & Verified Harvest Evidence
    // -------------------------------------------------------------------------

    @Transactional
    @PreAuthorize("hasAuthority('supply:update:own')")
    public CaptureSessionDto createCaptureSession(
            AuthenticatedPrincipal principal,
            CaptureSessionCreateRequest request
    ) {
        Farmer farmer = domainIdentityResolver.requireActiveFarmer(principal);

        if (request.supplyListingId() == null) {
            throw new IllegalArgumentException("Supply listing ID is required to start an evidence capture session");
        }
        SupplyListing listing = requireOwnedSupply(request.supplyListingId(), farmer);
        FarmerFarm farm = request.farmId() != null
                ? farmRepository.findByIdAndFarmerId(request.farmId(), farmer.getId())
                        .orElseThrow(() -> new AccessDeniedException("Farm not found or access denied"))
                : (listing != null ? listing.getFarm() : null);
        FarmerCrop crop = request.cropId() != null
                ? cropRepository.findWithFarmByIdAndFarmerId(request.cropId(), farmer.getId())
                        .orElseThrow(() -> new AccessDeniedException("Crop not found or access denied"))
                : (listing != null ? listing.getCrop() : null);

        byte[] nonceBytes = new byte[24];
        SECURE_RANDOM.nextBytes(nonceBytes);
        String nonce = HexFormat.of().formatHex(nonceBytes);

        Instant now = Instant.now();
        CaptureSession session = new CaptureSession();
        session.setSessionToken(UUID.randomUUID().toString());
        session.setChallengeNonce(nonce);
        session.setFarmer(farmer);
        session.setSupplyListing(listing);
        session.setFarm(farm);
        session.setCrop(crop);
        session.setStatus("OPEN");
        session.setExpiresAt(now.plus(CAPTURE_SESSION_TTL_MINUTES, ChronoUnit.MINUTES));
        session = captureSessionRepository.save(session);

        if (listing != null && listing.getVerificationStatus() == SupplyEvidenceStatus.NOT_SUBMITTED) {
            listing.setVerificationStatus(SupplyEvidenceStatus.CAPTURE_IN_PROGRESS);
            supplyRepository.save(listing);
        }

        return toSessionDto(session);
    }

    @Transactional
    @PreAuthorize("hasAuthority('supply:update:own') and @supplyGuard.isOwner(#listingId, principal)")
    public SubmitEvidenceResponse submitCaptureEvidence(
            AuthenticatedPrincipal principal,
            Long listingId,
            String sessionToken,
            String challengeNonce,
            String evidenceSource,
            BigDecimal latitude,
            BigDecimal longitude,
            Integer accuracyMeters,
            String locationSource,
            Instant deviceCapturedAt,
            List<MultipartFile> files,
            List<String> fileSources,
            List<Instant> fileCapturedAts
    ) {
        Farmer farmer = domainIdentityResolver.requireActiveFarmer(principal);
        SupplyListing listing = requireOwnedSupply(listingId, farmer);

        if (!hasText(sessionToken)) {
            throw new IllegalArgumentException("Capture session token is required");
        }
        if (!hasText(challengeNonce)) {
            throw new IllegalArgumentException("Capture challenge nonce is required");
        }

        CaptureSession session = captureSessionRepository
                .findBySessionTokenAndFarmerId(sessionToken.trim(), farmer.getId())
                .orElseThrow(() -> new AccessDeniedException("Capture session not found or access denied"));

        Instant now = Instant.now();
        if (!"OPEN".equals(session.getStatus()) || session.getSubmittedAt() != null) {
            throw new IllegalArgumentException("Capture session is no longer open (" + session.getStatus() + ")");
        }
        if (session.getExpiresAt().isBefore(now)) {
            session.setStatus("EXPIRED");
            captureSessionRepository.save(session);
            throw new IllegalArgumentException("Capture session has expired; start a fresh capture session");
        }
        if (session.getSupplyListing() == null || !Objects.equals(session.getSupplyListing().getId(), listing.getId())) {
            throw new AccessDeniedException("Capture session does not match this supply listing");
        }
        if (!Objects.equals(session.getChallengeNonce(), challengeNonce.trim())) {
            throw new IllegalArgumentException("Capture challenge nonce mismatch; start a fresh capture session");
        }

        if (files == null || files.isEmpty()) {
            throw new IllegalArgumentException("Attach at least one captured photograph");
        }
        if (fileSources != null && !fileSources.isEmpty() && fileSources.size() != files.size()) {
            throw new IllegalArgumentException("Evidence source list count must match uploaded file count");
        }
        if (fileCapturedAts != null && !fileCapturedAts.isEmpty() && fileCapturedAts.size() != files.size()) {
            throw new IllegalArgumentException("Evidence timestamp list count must match uploaded file count");
        }
        List<SupplyListingImage> existingImages = imageRepository.findByListingIdOrderBySortOrderAsc(listing.getId());
        if (existingImages.size() + files.size() > MAX_IMAGES_PER_LISTING) {
            throw new IllegalArgumentException("Maximum " + MAX_IMAGES_PER_LISTING + " images allowed per supply listing");
        }

        String fallbackPhotoSource = normalizeEvidenceSource(evidenceSource, true);
        boolean anyCamera = false;
        boolean anyUpload = false;

        int sortOrder = existingImages.size();
        Set<String> batchHashes = new HashSet<>();
        List<String> storedKeysForCleanup = new ArrayList<>();

        try {
            for (int i = 0; i < files.size(); i++) {
                MultipartFile file = files.get(i);
                String rawSource = (fileSources != null && i < fileSources.size())
                        ? fileSources.get(i)
                        : fallbackPhotoSource;
                String itemSource = normalizeEvidenceSource(rawSource, false);
                if ("CAMERA_CAPTURE".equals(itemSource)) {
                    anyCamera = true;
                } else {
                    anyUpload = true;
                }

                Instant rawCapturedAt = (fileCapturedAts != null && i < fileCapturedAts.size() && fileCapturedAts.get(i) != null)
                        ? fileCapturedAts.get(i)
                        : deviceCapturedAt;
                Instant itemCapturedAt = validateEvidenceTimestamp(rawCapturedAt, itemSource, session, now);

                PrivateStorageService.StoredHashedFileResult stored = storageService.storeHashedImage(
                        file,
                        "farmer-" + farmer.getId() + "/supply-" + listing.getId()
                );
                storedKeysForCleanup.add(stored.storageKey());

                if (!batchHashes.add(stored.sha256Hash())
                        || imageRepository.existsByListingFarmerIdAndSha256Hash(farmer.getId(), stored.sha256Hash())) {
                    throw new IllegalArgumentException(
                            "Duplicate image detected (" + stored.originalFileName() + " has an identical SHA-256 hash already submitted)");
                }

                SupplyListingImage img = new SupplyListingImage();
                img.setListing(listing);
                img.setCaptureSession(session);
                img.setStorageKey(stored.storageKey());
                img.setOriginalFileName(stored.originalFileName());
                img.setContentType(stored.contentType());
                img.setFileSizeBytes(stored.fileSizeBytes());
                img.setSha256Hash(stored.sha256Hash());
                img.setEvidenceSource(itemSource);
                img.setCapturedAt(itemCapturedAt);
                img.setSortOrder(sortOrder++);
                imageRepository.save(img);
            }
        } catch (RuntimeException ex) {
            for (String key : storedKeysForCleanup) {
                storageService.deleteIfExists(key);
            }
            throw ex;
        }

        List<String> warnings = new ArrayList<>();
        if (!anyCamera && anyUpload) {
            warnings.add("Standard file upload submitted; not classified as live browser camera capture.");
        } else if (anyCamera && anyUpload) {
            warnings.add("Mixed evidence batch recorded: live camera captures and uploaded files stored with per-item sources.");
        }

        boolean flagged = false;
        if ((latitude == null) != (longitude == null)) {
            throw new IllegalArgumentException("Provide both latitude and longitude when submitting coordinates");
        }
        if (latitude != null && longitude != null) {
            if (latitude.compareTo(new BigDecimal("-90")) < 0 || latitude.compareTo(new BigDecimal("90")) > 0
                    || longitude.compareTo(new BigDecimal("-180")) < 0 || longitude.compareTo(new BigDecimal("180")) > 0) {
                throw new IllegalArgumentException("Invalid GPS coordinate bounds");
            }
            String normLocSource = "BROWSER_GPS".equalsIgnoreCase(locationSource)
                    ? "BROWSER_GPS"
                    : "MANUAL_FALLBACK";
            if ("MANUAL_FALLBACK".equals(normLocSource)) {
                flagged = true;
                warnings.add("Manual location fallback recorded instead of live browser GPS.");
            }
            if (accuracyMeters != null && accuracyMeters > 200) {
                flagged = true;
                warnings.add("Low GPS precision reported (" + accuracyMeters + " m).");
            }

            LocationEvidence loc = new LocationEvidence();
            loc.setCaptureSession(session);
            loc.setSupplyListing(listing);
            loc.setFarmer(farmer);
            loc.setFarm(listing.getFarm());
            loc.setPlotReference(listing.getPlotReference());
            loc.setLatitude(latitude);
            loc.setLongitude(longitude);
            loc.setAccuracyMeters(accuracyMeters);
            loc.setEvidenceSource(normLocSource);
            loc.setDeviceCapturedAt(deviceCapturedAt);
            locationEvidenceRepository.save(loc);
        } else {
            flagged = true;
            warnings.add("No GPS coordinates recorded during capture session.");
        }

        session.setSupplyListing(listing);
        session.setStatus("SUBMITTED");
        session.setSubmittedAt(now);
        captureSessionRepository.save(session);

        SupplyEvidenceStatus nextEvidenceStatus = flagged
                ? SupplyEvidenceStatus.EVIDENCE_FLAGGED
                : SupplyEvidenceStatus.EVIDENCE_SUBMITTED;
        listing.setVerificationStatus(nextEvidenceStatus);
        listing.setEvidenceRemarks(warnings.isEmpty()
                ? "Capture session evidence submitted and queued for authorized verification review."
                : String.join(" ", warnings));

        String previousStatus = listing.getStatus().name();
        if (listing.getStatus() == SupplyStatus.DRAFT || listing.getStatus() == SupplyStatus.REJECTED) {
            listing.setStatus(SupplyStatus.PENDING_VERIFICATION);
            recordHistory(listing, principal.userId(), previousStatus, SupplyStatus.PENDING_VERIFICATION.name(),
                    "Evidence submitted via capture session " + session.getSessionToken());
        } else {
            recordHistory(listing, principal.userId(), previousStatus, previousStatus,
                    "Verified harvest evidence attached (" + nextEvidenceStatus.name() + ")");
        }

        listing = supplyRepository.save(listing);
        recordAudit(principal.userId(), "SUPPLY_EVIDENCE_SUBMITTED", listing.getId(),
                "{\"session\":\"" + session.getSessionToken() + "\",\"status\":\"" + nextEvidenceStatus.name() + "\"}");

        return new SubmitEvidenceResponse(
                toDetailDto(listing, farmer, LocalDate.now(IST)),
                toSessionDto(session),
                warnings
        );
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('supply:read:own') and @supplyGuard.isOwner(#listingId, principal)")
    public ImageBinaryPayload loadSupplyImageFile(
            AuthenticatedPrincipal principal,
            Long listingId,
            Long imageId
    ) {
        domainIdentityResolver.requireActiveFarmer(principal);
        SupplyListingImage image = imageRepository.findByIdAndListingId(imageId, listingId)
                .orElseThrow(() -> new AccessDeniedException("Supply image not found or access denied"));
        return buildImageBinaryPayload(image);
        // Commented by agent, reason: Extract shared image payload builder reused by farmer and admin image endpoints
        // byte[] bytes = storageService.loadFileBytes(image.getStorageKey());
        // String contentType = hasText(image.getContentType()) ? image.getContentType() : "image/jpeg";
        // String filename = hasText(image.getOriginalFileName()) ? image.getOriginalFileName() : "evidence-" + image.getId() + ".jpg";
        // return new ImageBinaryPayload(bytes, contentType, filename);
        // End commented by agent
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('admin:supply:read')")
    public List<SupplyDetailDto> listSuppliesForAdmin(
            SupplyStatus status,
            SupplyEvidenceStatus verificationStatus
    ) {
        LocalDate today = LocalDate.now(IST);
        return supplyRepository.findAllWithDetailsOrderByCreatedAtDesc().stream()
                .filter(s -> status == null || s.getStatus() == status)
                .filter(s -> verificationStatus == null || s.getVerificationStatus() == verificationStatus)
                .map(s -> toDetailDto(s, s.getFarmer(), today))
                .toList();
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('admin:supply:read')")
    public SupplyDetailDto getSupplyDetailForAdmin(Long listingId) {
        SupplyListing listing = supplyRepository.findWithDetailsById(listingId)
                .orElseThrow(() -> new IllegalArgumentException("Supply listing not found"));
        return toDetailDto(listing, listing.getFarmer(), LocalDate.now(IST));
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('admin:supply:read')")
    public ImageBinaryPayload loadSupplyImageForAdmin(Long listingId, Long imageId) {
        SupplyListingImage image = imageRepository.findByIdAndListingId(imageId, listingId)
                .orElseThrow(() -> new IllegalArgumentException("Supply image not found"));
        return buildImageBinaryPayload(image);
    }

    private ImageBinaryPayload buildImageBinaryPayload(SupplyListingImage image) {
        byte[] bytes = storageService.loadFileBytes(image.getStorageKey());
        String contentType = hasText(image.getContentType()) ? image.getContentType() : "image/jpeg";
        String filename = hasText(image.getOriginalFileName()) ? image.getOriginalFileName() : "evidence-" + image.getId() + ".jpg";
        return new ImageBinaryPayload(bytes, contentType, filename);
    }

    @Transactional
    @PreAuthorize("hasAuthority('supply:update:own') and @supplyGuard.isOwner(#listingId, principal)")
    public void deleteSupplyImage(
            AuthenticatedPrincipal principal,
            Long listingId,
            Long imageId
    ) {
        Farmer farmer = domainIdentityResolver.requireActiveFarmer(principal);
        SupplyListing listing = requireOwnedSupply(listingId, farmer);
        SupplyListingImage image = imageRepository.findByIdAndListingId(imageId, listing.getId())
                .orElseThrow(() -> new AccessDeniedException("Supply image not found or access denied"));
        String key = image.getStorageKey();
        imageRepository.delete(image);
        storageService.deleteIfExists(key);
        recordAudit(principal.userId(), "SUPPLY_IMAGE_REMOVED", listing.getId(),
                "{\"imageId\":" + imageId + "}");
    }

    // -------------------------------------------------------------------------
    // Authorized Admin Verification & Inspection Decisions
    // -------------------------------------------------------------------------

    @Transactional
    @PreAuthorize("hasAuthority('admin:supply:moderate')")
    public SupplyDetailDto applyAdminVerificationDecision(
            AuthenticatedPrincipal adminPrincipal,
            Long listingId,
            AdminVerificationDecisionRequest request
    ) {
        if (request == null || request.verificationStatus() == null) {
            throw new IllegalArgumentException("Verification status decision is required");
        }
        SupplyListing listing = supplyRepository.findById(listingId)
                .orElseThrow(() -> new IllegalArgumentException("Supply listing not found"));
        if (listing.getStatus() == SupplyStatus.DRAFT) {
            throw new IllegalStateException("Draft supply listings cannot be verified before submission");
        }
        Farmer farmer = listing.getFarmer();

        InspectionStatus effectiveInspection = request.inspectionStatus() != null
                ? request.inspectionStatus()
                : listing.getInspectionStatus();
        if (request.verificationStatus() == SupplyEvidenceStatus.EVIDENCE_ACCEPTED) {
            if (effectiveInspection == InspectionStatus.FAILED) {
                throw new IllegalStateException("Supply listing failed quality inspection and cannot be verified");
            }
            if (!imageRepository.existsByListingId(listingId) && effectiveInspection != InspectionStatus.PASSED) {
                throw new IllegalStateException("Cannot approve supply verification without uploaded evidence or passed inspection");
            }
        }

        SupplyEvidenceStatus prevEvidence = listing.getVerificationStatus();
        listing.setVerificationStatus(request.verificationStatus());
        if (hasText(request.remarks())) {
            listing.setEvidenceRemarks(request.remarks().trim());
        }
        boolean hasReservedStock = listing.getQuantityReserved() != null
                && listing.getQuantityReserved().compareTo(BigDecimal.ZERO) > 0;
        if (request.verificationStatus() == SupplyEvidenceStatus.EVIDENCE_ACCEPTED
                && effectiveInspection != InspectionStatus.FAILED) {
            listing.setVerifiedAt(Instant.now());
            if (listing.getStatus() == SupplyStatus.PENDING_VERIFICATION) {
                String prevStatus = listing.getStatus().name();
                listing.setStatus(SupplyStatus.AVAILABLE);
                recordHistory(listing, adminPrincipal.userId(), prevStatus, SupplyStatus.AVAILABLE.name(),
                        "Approved after supply verification review");
            }
        } else if (request.verificationStatus() == SupplyEvidenceStatus.EVIDENCE_REJECTED
                || effectiveInspection == InspectionStatus.FAILED) {
            listing.setVerifiedAt(null);
            String prevStatus = listing.getStatus().name();
            if (listing.getStatus() == SupplyStatus.PENDING_VERIFICATION
                    || listing.getStatus() == SupplyStatus.AVAILABLE
                    || listing.getStatus() == SupplyStatus.PAUSED) {
                if (hasReservedStock) {
                    throw new IllegalStateException("Cannot reject supply listing with active reservations");
                }
                listing.setStatus(SupplyStatus.REJECTED);
                recordHistory(listing, adminPrincipal.userId(), prevStatus, SupplyStatus.REJECTED.name(),
                        hasText(request.remarks()) ? request.remarks().trim() : "Rejected during verification review");
            }
        } else {
            listing.setVerifiedAt(null);
            if ((listing.getStatus() == SupplyStatus.AVAILABLE || listing.getStatus() == SupplyStatus.PAUSED)
                    && !hasReservedStock) {
                String prevStatus = listing.getStatus().name();
                listing.setStatus(SupplyStatus.PENDING_VERIFICATION);
                recordHistory(listing, adminPrincipal.userId(), prevStatus, SupplyStatus.PENDING_VERIFICATION.name(),
                        "Verification status reverted to review");
            }
        }
        // Commented by agent, reason: Guard Admin verification transitions against DRAFT/FAILED/missing-evidence and clear verifiedAt on downgrade/rejection
        // if (request.verificationStatus() == SupplyEvidenceStatus.EVIDENCE_ACCEPTED) {
        //     listing.setVerifiedAt(Instant.now());
        //     if (listing.getStatus() == SupplyStatus.PENDING_VERIFICATION) {
        //         String prevStatus = listing.getStatus().name();
        //         listing.setStatus(SupplyStatus.AVAILABLE);
        //         recordHistory(listing, adminPrincipal.userId(), prevStatus, SupplyStatus.AVAILABLE.name(),
        //                 "Approved after supply verification review");
        //     }
        // } else if (request.verificationStatus() == SupplyEvidenceStatus.EVIDENCE_REJECTED) {
        //     String prevStatus = listing.getStatus().name();
        //     if (listing.getStatus() == SupplyStatus.PENDING_VERIFICATION || listing.getStatus() == SupplyStatus.AVAILABLE) {
        //         listing.setStatus(SupplyStatus.REJECTED);
        //         recordHistory(listing, adminPrincipal.userId(), prevStatus, SupplyStatus.REJECTED.name(),
        //                 hasText(request.remarks()) ? request.remarks().trim() : "Rejected during verification review");
        //     }
        // }
        // End commented by agent

        if (request.inspectionStatus() != null) {
            listing.setInspectionStatus(request.inspectionStatus());
            QualityInspection inspection = new QualityInspection();
            inspection.setSupplyListing(listing);
            userRepository.findById(adminPrincipal.userId()).ifPresent(inspection::setInspectorUser);
            inspection.setInspectionStatus(request.inspectionStatus());
            inspection.setGradeObserved(request.gradeObserved() != null ? request.gradeObserved() : listing.getQuality());
            inspection.setNotes(trimToNull(request.remarks()));
            if (request.inspectionStatus() == InspectionStatus.PASSED
                    || request.inspectionStatus() == InspectionStatus.FAILED) {
                inspection.setInspectedAt(Instant.now());
            }
            inspectionRepository.save(inspection);
        }

        listing = supplyRepository.save(listing);
        recordAudit(adminPrincipal.userId(), "ADMIN_VERIFY_SUPPLY", listing.getId(),
                "{\"from\":\"" + prevEvidence.name() + "\",\"to\":\"" + request.verificationStatus().name() + "\"}");

        return toDetailDto(listing, farmer, LocalDate.now(IST));
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private SupplyListing requireOwnedSupply(Long listingId, Farmer farmer) {
        return supplyRepository.findByIdAndFarmerRoleAccountId(listingId, farmer.getRoleAccount().getId())
                .orElseThrow(() -> new AccessDeniedException("Supply listing is not accessible"));
    }

    private String normalizeEvidenceSource(String raw, boolean allowDefault) {
        if (!hasText(raw)) {
            if (allowDefault) return "FILE_UPLOAD";
            throw new IllegalArgumentException("Evidence source is required for each uploaded item");
        }
        String upper = raw.trim().toUpperCase(Locale.ROOT);
        if ("CAMERA_CAPTURE".equals(upper) || "FILE_UPLOAD".equals(upper)) {
            return upper;
        }
        throw new IllegalArgumentException("Unsupported evidence source: " + raw);
    }

    private Instant validateEvidenceTimestamp(
            Instant rawCapturedAt,
            String itemSource,
            CaptureSession session,
            Instant serverNow
    ) {
        if (rawCapturedAt == null) {
            return serverNow;
        }
        if (rawCapturedAt.isAfter(serverNow.plus(5, ChronoUnit.MINUTES))) {
            throw new IllegalArgumentException("Captured timestamp cannot be in the future");
        }
        if ("CAMERA_CAPTURE".equals(itemSource) && session.getCreatedAt() != null
                && rawCapturedAt.isBefore(session.getCreatedAt().minusSeconds(60))) {
            throw new IllegalArgumentException("Live camera capture timestamp predates the active capture session");
        }
        return rawCapturedAt;
    }

    private Product resolveProduct(Long productId, String productName, FarmerCrop crop) {
        String cleanName = hasText(productName)
                ? productName.trim()
                : (crop != null && hasText(crop.getCropName()) ? crop.getCropName().trim() : null);

        if (productId != null) {
            Product selected = productRepository.findById(productId)
                    .orElseThrow(() -> new IllegalArgumentException("Selected product does not exist"));
            if (cleanName == null || selected.getName().equalsIgnoreCase(cleanName)) {
                return selected;
            }
        }
        if (crop != null && crop.getProduct() != null
                && (cleanName == null || crop.getProduct().getName().equalsIgnoreCase(cleanName))) {
            return crop.getProduct();
        }
        if (cleanName == null) {
            throw new IllegalArgumentException("Select a registered crop or specify a produce name");
        }
        return productRepository.findByNameIgnoreCase(cleanName)
                .orElseGet(() -> {
                    Product p = new Product();
                    p.setName(cleanName);
                    p.setCategory("Farm Produce");
                    p.setBaseUnit(QuantityUnit.KG);
                    p.setActive(true);
                    return productRepository.save(p);
                });
    }

    private void validateSupplyDates(LocalDate harvestDate, LocalDate availableFrom, LocalDate availableUntil) {
        if (availableFrom != null && availableUntil != null && availableUntil.isBefore(availableFrom)) {
            throw new IllegalArgumentException("Available until date cannot be earlier than available from date");
        }
        if (harvestDate != null && availableUntil != null && availableUntil.isBefore(harvestDate)) {
            throw new IllegalArgumentException("Available until date cannot be earlier than harvest date");
        }
    }

    private boolean isPermittedFarmerTransition(SupplyStatus current, SupplyStatus target) {
        return switch (current) {
            case DRAFT -> EnumSet.of(SupplyStatus.PENDING_VERIFICATION, SupplyStatus.CANCELLED).contains(target);
            case PENDING_VERIFICATION -> EnumSet.of(SupplyStatus.PAUSED, SupplyStatus.DRAFT, SupplyStatus.CANCELLED).contains(target);
            case AVAILABLE -> EnumSet.of(SupplyStatus.PAUSED, SupplyStatus.CANCELLED).contains(target);
            case PAUSED -> EnumSet.of(SupplyStatus.AVAILABLE, SupplyStatus.PENDING_VERIFICATION, SupplyStatus.CANCELLED).contains(target);
            case PARTIALLY_ALLOCATED -> EnumSet.of(SupplyStatus.PAUSED).contains(target);
            case REJECTED, EXPIRED -> EnumSet.of(SupplyStatus.DRAFT, SupplyStatus.PENDING_VERIFICATION, SupplyStatus.CANCELLED).contains(target);
            default -> false;
        };
    }

    private boolean isExpired(SupplyListing s, LocalDate today) {
        if (s.getStatus() == SupplyStatus.EXPIRED) return true;
        return s.getAvailableUntil() != null
                && s.getAvailableUntil().isBefore(today)
                && EnumSet.of(SupplyStatus.AVAILABLE, SupplyStatus.PAUSED, SupplyStatus.PENDING_VERIFICATION).contains(s.getStatus());
    }

    private String resolveReadableLocation(String explicitLoc, FarmerFarm farm, Farmer farmer) {
        if (hasText(explicitLoc)) return explicitLoc.trim();
        if (farm != null) {
            List<String> parts = new ArrayList<>();
            if (hasText(farm.getVillage())) parts.add(farm.getVillage().trim());
            if (hasText(farm.getDistrict())) parts.add(farm.getDistrict().trim());
            if (hasText(farm.getState())) parts.add(farm.getState().trim());
            if (!parts.isEmpty()) return String.join(", ", parts);
        }
        return farmer.getFarmLocation();
    }

    private SupplyDetailDto toDetailDto(SupplyListing s, Farmer farmer, LocalDate today) {
        List<SupplyListingImage> images = imageRepository.findByListingIdOrderBySortOrderAsc(s.getId());
        List<LocationEvidence> locations = locationEvidenceRepository.findBySupplyListingIdOrderByServerReceivedAtDesc(s.getId());
        List<SupplyStatusHistory> history = statusHistoryRepository.findBySupplyListingIdOrderByChangedAtDesc(s.getId());
        List<QualityInspection> inspections = inspectionRepository.findBySupplyListingIdOrderByCreatedAtDesc(s.getId());
        List<AuditLog> audits = auditLogRepository.findByEntityTypeAndEntityIdOrderByOccurredAtDesc("SUPPLY_LISTING", s.getId());

        boolean hasCameraCapture = images.stream().anyMatch(i -> "CAMERA_CAPTURE".equals(i.getEvidenceSource()));
        boolean hasLocationEvidence = !locations.isEmpty();
        boolean physicallyInspected = s.getInspectionStatus() == InspectionStatus.PASSED;

        TrustSignalsDto trust = new TrustSignalsDto(
                farmer.getVerificationStatus() == VerificationStatus.VERIFIED,
                hasCameraCapture,
                hasLocationEvidence,
                physicallyInspected
        );

        boolean expired = isExpired(s, today);
        String effectiveStatus = expired ? SupplyStatus.EXPIRED.name() : s.getStatus().name();

        return new SupplyDetailDto(
                s.getId(),
                farmer.getId(),
                s.getFarm() != null ? s.getFarm().getId() : null,
                s.getFarm() != null ? s.getFarm().getFarmName() : null,
                s.getCrop() != null ? s.getCrop().getId() : null,
                s.getCrop() != null ? s.getCrop().getCropName() : null,
                s.getCropVariety(),
                s.getPlotReference(),
                s.getProduct().getId(),
                s.getProduct().getName(),
                s.getProduct().getCategory(),
                s.getQuantityAvailable(),
                s.getQuantityReserved(),
                s.getUnreservedQuantity().max(BigDecimal.ZERO),
                s.getUnit(),
                s.getExpectedPricePerUnit(),
                s.getCurrency(),
                s.getQuality(),
                s.getLocation(),
                s.getPackagingDetails(),
                s.getDescription(),
                s.getHarvestDate(),
                s.getAvailableFrom(),
                s.getAvailableUntil(),
                s.getStatus(),
                effectiveStatus,
                s.getVerificationStatus(),
                s.getInspectionStatus(),
                s.getEvidenceRemarks(),
                s.getVerifiedAt(),
                expired,
                trust,
                images.stream().map(i -> new SupplyImageDto(
                        i.getId(),
                        i.getEvidenceSource(),
                        i.getOriginalFileName(),
                        i.getContentType(),
                        i.getFileSizeBytes(),
                        i.getSha256Hash(),
                        i.getCaptureSession() != null ? i.getCaptureSession().getSessionToken() : null,
                        i.getCapturedAt(),
                        i.getCreatedAt(),
                        "/api/farmer/supply-portal/" + s.getId() + "/images/" + i.getId()
                )).toList(),
                locations.stream().map(l -> new LocationEvidenceDto(
                        l.getId(),
                        l.getEvidenceSource(),
                        l.getLatitude(),
                        l.getLongitude(),
                        l.getAccuracyMeters(),
                        l.getPlotReference(),
                        l.getDeviceCapturedAt(),
                        l.getServerReceivedAt()
                )).toList(),
                history.stream().map(this::toHistoryDto).toList(),
                inspections.stream().map(q -> new QualityInspectionDto(
                        q.getId(),
                        q.getInspectionStatus(),
                        q.getGradeObserved(),
                        q.getNotes(),
                        q.getInspectedAt(),
                        q.getCreatedAt()
                )).toList(),
                audits.stream().map(a -> new AuditEventDto(
                        a.getId(),
                        a.getAction(),
                        a.getMetadataJson(),
                        a.getOccurredAt()
                )).toList(),
                s.getCreatedAt(),
                s.getUpdatedAt()
        );
    }

    private StatusHistoryDto toHistoryDto(SupplyStatusHistory h) {
        return new StatusHistoryDto(h.getId(), h.getFromStatus(), h.getToStatus(), h.getReason(), h.getChangedAt());
    }

    private CaptureSessionDto toSessionDto(CaptureSession s) {
        return new CaptureSessionDto(
                s.getId(),
                s.getSessionToken(),
                s.getChallengeNonce(),
                s.getSupplyListing() != null ? s.getSupplyListing().getId() : null,
                s.getFarm() != null ? s.getFarm().getId() : null,
                s.getCrop() != null ? s.getCrop().getId() : null,
                s.getStatus(),
                s.getExpiresAt(),
                s.getSubmittedAt(),
                s.getCreatedAt()
        );
    }

    private void recordHistory(SupplyListing listing, Long actorUserId, String from, String to, String reason) {
        SupplyStatusHistory history = new SupplyStatusHistory();
        history.setSupplyListing(listing);
        if (actorUserId != null) {
            userRepository.findById(actorUserId).ifPresent(history::setActorUser);
        }
        history.setFromStatus(from);
        history.setToStatus(to);
        history.setReason(reason);
        statusHistoryRepository.save(history);
    }

    private void recordAudit(Long actorUserId, String action, Long entityId, String metadataJson) {
        AuditLog audit = new AuditLog();
        if (actorUserId != null) {
            userRepository.findById(actorUserId).ifPresent(audit::setActorUser);
        }
        audit.setAction(action);
        audit.setEntityType("SUPPLY_LISTING");
        audit.setEntityId(entityId);
        audit.setMetadataJson(metadataJson);
        auditLogRepository.save(audit);
    }

    private boolean hasText(String val) {
        return val != null && !val.isBlank();
    }

    private String trimToNull(String val) {
        if (val == null) return null;
        String trimmed = val.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    public record ImageBinaryPayload(byte[] bytes, String contentType, String filename) {
    }
}
