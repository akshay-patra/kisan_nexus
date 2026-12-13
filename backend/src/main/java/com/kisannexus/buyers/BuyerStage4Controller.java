package com.kisannexus.buyers;

import com.kisannexus.buyers.dto.BuyerStage4Dtos.*;
import com.kisannexus.common.enums.VerificationDocumentType;
import com.kisannexus.security.AuthenticatedPrincipal;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/buyer/stage4")
public class BuyerStage4Controller {

    private final BuyerStage4Service stage4Service;

    public BuyerStage4Controller(BuyerStage4Service stage4Service) {
        this.stage4Service = stage4Service;
    }

    @GetMapping("/profile")
    public ResponseEntity<BuyerFullProfileDto> getFullProfile(
            @AuthenticationPrincipal AuthenticatedPrincipal principal
    ) {
        return ResponseEntity.ok(stage4Service.getFullProfile(principal));
    }

    @PutMapping("/profile/business")
    public ResponseEntity<BuyerFullProfileDto> updateBusinessInfo(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @Valid @RequestBody UpdateBuyerBusinessInfoRequest request
    ) {
        return ResponseEntity.ok(stage4Service.updateBusinessInfo(principal, request));
    }

    @PutMapping("/profile/contact")
    public ResponseEntity<BuyerFullProfileDto> updateContactInfo(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @Valid @RequestBody UpdateBuyerContactRequest request
    ) {
        return ResponseEntity.ok(stage4Service.updateContactInfo(principal, request));
    }

    @PutMapping("/profile/location")
    public ResponseEntity<BuyerFullProfileDto> updateLocationInfo(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @Valid @RequestBody UpdateBuyerLocationRequest request
    ) {
        return ResponseEntity.ok(stage4Service.updateLocationInfo(principal, request));
    }

    @PostMapping(value = "/profile/logo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<BuyerFullProfileDto> uploadLogo(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @RequestPart("file") MultipartFile file
    ) {
        return ResponseEntity.ok(stage4Service.uploadLogo(principal, file));
    }

    @GetMapping("/profile/logo")
    public ResponseEntity<byte[]> getLogo(
            @AuthenticationPrincipal AuthenticatedPrincipal principal
    ) {
        BuyerStage4Service.BinaryPayload payload = stage4Service.loadLogo(principal);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(payload.contentType()))
                .cacheControl(CacheControl.noStore())
                .body(payload.bytes());
    }

    @DeleteMapping("/profile/logo")
    public ResponseEntity<BuyerFullProfileDto> deleteLogo(
            @AuthenticationPrincipal AuthenticatedPrincipal principal
    ) {
        return ResponseEntity.ok(stage4Service.deleteLogo(principal));
    }

    // Verification & Document Management
    @GetMapping("/verification")
    public ResponseEntity<BuyerVerificationOverviewDto> getVerificationOverview(
            @AuthenticationPrincipal AuthenticatedPrincipal principal
    ) {
        return ResponseEntity.ok(stage4Service.getVerificationOverview(principal));
    }

    @PostMapping(value = "/documents", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<BuyerDocumentDto> uploadDocument(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @RequestParam("documentType") VerificationDocumentType documentType,
            @RequestParam(value = "documentName", required = false) String documentName,
            @RequestParam(value = "expiryDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate expiryDate,
            @RequestPart("file") MultipartFile file
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(stage4Service.uploadDocument(principal, documentType, documentName, expiryDate, file));
    }

    @PostMapping(value = "/documents/{docId}/replace", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<BuyerDocumentDto> replaceDocument(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long docId,
            @RequestParam(value = "documentName", required = false) String documentName,
            @RequestParam(value = "expiryDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate expiryDate,
            @RequestPart("file") MultipartFile file
    ) {
        return ResponseEntity.ok(stage4Service.replaceDocument(principal, docId, documentName, expiryDate, file));
    }

    @GetMapping("/documents/{docId}/file")
    public ResponseEntity<byte[]> downloadDocumentFile(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long docId
    ) {
        BuyerStage4Service.BinaryPayload payload = stage4Service.loadDocumentFile(principal, docId);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(payload.contentType()))
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + payload.filename() + "\"")
                .body(payload.bytes());
    }

    @DeleteMapping("/documents/{docId}")
    public ResponseEntity<Map<String, String>> deleteDocument(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long docId
    ) {
        stage4Service.deleteDocument(principal, docId);
        return ResponseEntity.ok(Map.of("message", "Document deleted"));
    }

    // Delivery Addresses
    @GetMapping("/addresses")
    public ResponseEntity<List<BuyerDeliveryAddressDto>> listAddresses(
            @AuthenticationPrincipal AuthenticatedPrincipal principal
    ) {
        return ResponseEntity.ok(stage4Service.listAddresses(principal));
    }

    @PostMapping("/addresses")
    public ResponseEntity<BuyerDeliveryAddressDto> createAddress(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @Valid @RequestBody DeliveryAddressUpsertRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(stage4Service.createAddress(principal, request));
    }

    @PutMapping("/addresses/{addressId}")
    public ResponseEntity<BuyerDeliveryAddressDto> updateAddress(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long addressId,
            @Valid @RequestBody DeliveryAddressUpsertRequest request
    ) {
        return ResponseEntity.ok(stage4Service.updateAddress(principal, addressId, request));
    }

    @PatchMapping("/addresses/{addressId}/default")
    public ResponseEntity<BuyerDeliveryAddressDto> setDefaultAddress(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long addressId
    ) {
        return ResponseEntity.ok(stage4Service.setDefaultAddress(principal, addressId));
    }

    @DeleteMapping("/addresses/{addressId}")
    public ResponseEntity<Map<String, String>> deleteAddress(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long addressId
    ) {
        stage4Service.deleteAddress(principal, addressId);
        return ResponseEntity.ok(Map.of("message", "Delivery address removed"));
    }
}
