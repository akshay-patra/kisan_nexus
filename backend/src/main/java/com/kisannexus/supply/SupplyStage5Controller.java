package com.kisannexus.supply;

import com.kisannexus.security.AuthenticatedPrincipal;
import com.kisannexus.supply.dto.SupplyStage5Dtos.*;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/farmer/supply-portal")
public class SupplyStage5Controller {

    private final SupplyStage5Service stage5Service;

    public SupplyStage5Controller(SupplyStage5Service stage5Service) {
        this.stage5Service = stage5Service;
    }

    @GetMapping
    public ResponseEntity<FarmerSupplyPortalListResponse> listSuppliesOverview(
            @AuthenticationPrincipal AuthenticatedPrincipal principal
    ) {
        return ResponseEntity.ok(stage5Service.listSuppliesOverview(principal));
    }

    @GetMapping("/{listingId}")
    public ResponseEntity<SupplyDetailDto> getSupplyDetail(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long listingId
    ) {
        return ResponseEntity.ok(stage5Service.getSupplyDetail(principal, listingId));
    }

    @PostMapping
    public ResponseEntity<SupplyDetailDto> createSupply(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @Valid @RequestBody SupplyStage5CreateRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(stage5Service.createSupply(principal, request));
    }

    @PutMapping("/{listingId}")
    public ResponseEntity<SupplyDetailDto> updateSupply(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long listingId,
            @Valid @RequestBody SupplyStage5UpdateRequest request
    ) {
        return ResponseEntity.ok(stage5Service.updateSupply(principal, listingId, request));
    }

    @PatchMapping("/{listingId}/status")
    public ResponseEntity<SupplyDetailDto> transitionStatus(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long listingId,
            @Valid @RequestBody SupplyStatusTransitionRequest request
    ) {
        return ResponseEntity.ok(stage5Service.transitionStatus(principal, listingId, request));
    }

    @DeleteMapping("/{listingId}")
    public ResponseEntity<Map<String, String>> deleteSupply(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long listingId
    ) {
        stage5Service.deleteSupply(principal, listingId);
        return ResponseEntity.ok(Map.of("message", "Supply listing deleted"));
    }

    @PostMapping("/capture-sessions")
    public ResponseEntity<CaptureSessionDto> createCaptureSession(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @RequestBody(required = false) CaptureSessionCreateRequest request
    ) {
        CaptureSessionCreateRequest safeReq = request != null
                ? request
                : new CaptureSessionCreateRequest(null, null, null);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(stage5Service.createCaptureSession(principal, safeReq));
    }

    @PostMapping(value = "/{listingId}/evidence", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<SubmitEvidenceResponse> submitCaptureEvidence(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long listingId,
            @RequestParam("sessionToken") String sessionToken,
            @RequestParam(value = "challengeNonce", required = false) String challengeNonce,
            @RequestParam(value = "evidenceSource", defaultValue = "CAMERA_CAPTURE") String evidenceSource,
            @RequestParam(value = "latitude", required = false) BigDecimal latitude,
            @RequestParam(value = "longitude", required = false) BigDecimal longitude,
            @RequestParam(value = "accuracyMeters", required = false) Integer accuracyMeters,
            @RequestParam(value = "locationSource", required = false) String locationSource,
            @RequestParam(value = "deviceCapturedAt", required = false) Instant deviceCapturedAt,
            @RequestPart("files") List<MultipartFile> files,
            @RequestParam(value = "fileSources", required = false) List<String> fileSources,
            @RequestParam(value = "fileCapturedAts", required = false) List<Instant> fileCapturedAts
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(
                stage5Service.submitCaptureEvidence(
                        principal,
                        listingId,
                        sessionToken,
                        challengeNonce,
                        evidenceSource,
                        latitude,
                        longitude,
                        accuracyMeters,
                        locationSource,
                        deviceCapturedAt,
                        files,
                        fileSources,
                        fileCapturedAts
                )
        );
    }

    @GetMapping("/{listingId}/images/{imageId}")
    public ResponseEntity<byte[]> downloadSupplyImage(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long listingId,
            @PathVariable Long imageId
    ) {
        SupplyStage5Service.ImageBinaryPayload payload = stage5Service.loadSupplyImageFile(principal, listingId, imageId);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(payload.contentType()))
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + payload.filename() + "\"")
                .body(payload.bytes());
    }

    @DeleteMapping("/{listingId}/images/{imageId}")
    public ResponseEntity<Map<String, String>> deleteSupplyImage(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long listingId,
            @PathVariable Long imageId
    ) {
        stage5Service.deleteSupplyImage(principal, listingId, imageId);
        return ResponseEntity.ok(Map.of("message", "Evidence image removed"));
    }
}
