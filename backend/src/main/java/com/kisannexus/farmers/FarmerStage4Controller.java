package com.kisannexus.farmers;

import com.kisannexus.authorization.DomainIdentityResolver;
import com.kisannexus.common.enums.VerificationDocumentType;
import com.kisannexus.farmers.dto.FarmerStage4Dtos.*;
import com.kisannexus.security.AuthenticatedPrincipal;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.Map;

@RestController
@RequestMapping("/api/farmer")
public class FarmerStage4Controller {

    private final DomainIdentityResolver domainIdentityResolver;
    private final FarmerStage4Service stage4Service;

    public FarmerStage4Controller(
            DomainIdentityResolver domainIdentityResolver,
            FarmerStage4Service stage4Service
    ) {
        this.domainIdentityResolver = domainIdentityResolver;
        this.stage4Service = stage4Service;
    }

    // -------------------------------------------------------------------------
    // Farms & Land / Location / Infrastructure
    // -------------------------------------------------------------------------

    @GetMapping("/farms")
    @PreAuthorize("hasAuthority('farmer:profile:read')")
    public ResponseEntity<FarmListResponse> listFarms(
            @AuthenticationPrincipal AuthenticatedPrincipal principal
    ) {
        Farmer farmer = domainIdentityResolver.requireActiveFarmer(principal);
        return ResponseEntity.ok(stage4Service.listFarms(farmer));
    }

    @PostMapping("/farms")
    @PreAuthorize("hasAuthority('farmer:profile:update')")
    public ResponseEntity<FarmItemDto> createFarm(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @Valid @RequestBody FarmUpsertRequest request
    ) {
        Farmer farmer = domainIdentityResolver.requireActiveFarmer(principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(stage4Service.createFarm(farmer, request));
    }

    @PutMapping("/farms/{farmId}")
    @PreAuthorize("hasAuthority('farmer:profile:update')")
    public ResponseEntity<FarmItemDto> updateFarm(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long farmId,
            @Valid @RequestBody FarmUpsertRequest request
    ) {
        Farmer farmer = domainIdentityResolver.requireActiveFarmer(principal);
        return ResponseEntity.ok(stage4Service.updateFarm(farmer, farmId, request));
    }

    @PutMapping("/farms/{farmId}/location")
    @PreAuthorize("hasAuthority('farmer:profile:update')")
    public ResponseEntity<FarmItemDto> updateFarmLocation(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long farmId,
            @Valid @RequestBody FarmLocationUpdateRequest request
    ) {
        Farmer farmer = domainIdentityResolver.requireActiveFarmer(principal);
        return ResponseEntity.ok(stage4Service.updateFarmLocation(farmer, farmId, request));
    }

    @DeleteMapping("/farms/{farmId}")
    @PreAuthorize("hasAuthority('farmer:profile:update')")
    public ResponseEntity<Map<String, String>> deleteFarm(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long farmId
    ) {
        Farmer farmer = domainIdentityResolver.requireActiveFarmer(principal);
        stage4Service.deleteFarm(farmer, farmId);
        return ResponseEntity.ok(Map.of("message", "Farm removed"));
    }

    // -------------------------------------------------------------------------
    // Crops, Cultivation Activities & Harvest
    // -------------------------------------------------------------------------

    @GetMapping("/crops")
    @PreAuthorize("hasAuthority('farmer:profile:read')")
    public ResponseEntity<FarmerCropListResponse> listCrops(
            @AuthenticationPrincipal AuthenticatedPrincipal principal
    ) {
        Farmer farmer = domainIdentityResolver.requireActiveFarmer(principal);
        return ResponseEntity.ok(stage4Service.listCrops(farmer));
    }

    @PostMapping("/crops")
    @PreAuthorize("hasAuthority('farmer:profile:update')")
    public ResponseEntity<FarmerCropDto> createCrop(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @Valid @RequestBody CropUpsertRequest request
    ) {
        Farmer farmer = domainIdentityResolver.requireActiveFarmer(principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(stage4Service.createCrop(farmer, request));
    }

    @PutMapping("/crops/{cropId}")
    @PreAuthorize("hasAuthority('farmer:profile:update')")
    public ResponseEntity<FarmerCropDto> updateCrop(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long cropId,
            @Valid @RequestBody CropUpsertRequest request
    ) {
        Farmer farmer = domainIdentityResolver.requireActiveFarmer(principal);
        return ResponseEntity.ok(stage4Service.updateCrop(farmer, cropId, request));
    }

    @PostMapping("/crops/{cropId}/activities")
    @PreAuthorize("hasAuthority('farmer:profile:update')")
    public ResponseEntity<CultivationActivityDto> addActivity(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long cropId,
            @Valid @RequestBody CultivationActivityRequest request
    ) {
        Farmer farmer = domainIdentityResolver.requireActiveFarmer(principal);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(stage4Service.addCultivationActivity(farmer, cropId, request));
    }

    @DeleteMapping("/crops/{cropId}")
    @PreAuthorize("hasAuthority('farmer:profile:update')")
    public ResponseEntity<Map<String, String>> deleteCrop(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long cropId
    ) {
        Farmer farmer = domainIdentityResolver.requireActiveFarmer(principal);
        stage4Service.deleteCrop(farmer, cropId);
        return ResponseEntity.ok(Map.of("message", "Crop record removed"));
    }

    // -------------------------------------------------------------------------
    // Document Management & Private Authorized Download
    // -------------------------------------------------------------------------

    @GetMapping("/documents")
    @PreAuthorize("hasAuthority('farmer:profile:read')")
    public ResponseEntity<FarmerDocumentListResponse> listDocuments(
            @AuthenticationPrincipal AuthenticatedPrincipal principal
    ) {
        Farmer farmer = domainIdentityResolver.requireActiveFarmer(principal);
        return ResponseEntity.ok(stage4Service.listDocuments(farmer));
    }

    @PostMapping(value = "/documents", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('farmer:profile:update')")
    public ResponseEntity<FarmerDocumentDto> uploadDocument(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @RequestParam("documentType") VerificationDocumentType documentType,
            @RequestParam(value = "documentCategory", required = false) String documentCategory,
            @RequestParam(value = "documentName", required = false) String documentName,
            @RequestParam(value = "expiryDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate expiryDate,
            @RequestParam(value = "farmId", required = false) Long farmId,
            @RequestPart("file") MultipartFile file
    ) {
        Farmer farmer = domainIdentityResolver.requireActiveFarmer(principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(
                stage4Service.uploadDocument(
                        farmer,
                        documentType,
                        documentCategory,
                        documentName,
                        expiryDate,
                        farmId,
                        file
                )
        );
    }

    @PostMapping(value = "/documents/{docId}/replace", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('farmer:profile:update')")
    public ResponseEntity<FarmerDocumentDto> replaceDocument(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long docId,
            @RequestParam(value = "documentName", required = false) String documentName,
            @RequestParam(value = "expiryDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate expiryDate,
            @RequestPart("file") MultipartFile file
    ) {
        Farmer farmer = domainIdentityResolver.requireActiveFarmer(principal);
        return ResponseEntity.ok(
                stage4Service.replaceDocument(farmer, docId, documentName, expiryDate, file)
        );
    }

    @GetMapping("/documents/{docId}/file")
    @PreAuthorize("hasAuthority('farmer:profile:read')")
    public ResponseEntity<byte[]> downloadDocumentFile(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long docId
    ) {
        Farmer farmer = domainIdentityResolver.requireActiveFarmer(principal);
        FarmerStage4Service.DocumentBinaryPayload payload = stage4Service.loadDocumentFile(farmer, docId);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(payload.contentType()))
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + payload.filename() + "\"")
                .body(payload.bytes());
    }

    @DeleteMapping("/documents/{docId}")
    @PreAuthorize("hasAuthority('farmer:profile:update')")
    public ResponseEntity<Map<String, String>> deleteDocument(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long docId
    ) {
        Farmer farmer = domainIdentityResolver.requireActiveFarmer(principal);
        stage4Service.deleteDocument(farmer, docId);
        return ResponseEntity.ok(Map.of("message", "Document deleted"));
    }
}
