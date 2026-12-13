package com.kisannexus.supply;

import com.kisannexus.common.enums.SupplyStatus;
import com.kisannexus.common.storage.PrivateStorageService;
import com.kisannexus.requirements.RequirementService;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/marketplace")
public class MarketplaceController {

    private final SupplyService supplyService;
    private final RequirementService requirementService;
    private final SupplyRepository supplyRepository;
    private final SupplyListingImageRepository imageRepository;
    private final PrivateStorageService privateStorageService;

    public MarketplaceController(
            SupplyService supplyService,
            RequirementService requirementService,
            SupplyRepository supplyRepository,
            SupplyListingImageRepository imageRepository,
            PrivateStorageService privateStorageService
    ) {
        this.supplyService = supplyService;
        this.requirementService = requirementService;
        this.supplyRepository = supplyRepository;
        this.imageRepository = imageRepository;
        this.privateStorageService = privateStorageService;
    }

    @GetMapping("/supply")
    public ResponseEntity<List<SupplyService.PublicSupplySummary>> browseSupply() {
        return ResponseEntity.ok(supplyService.browsePublicMarketplace());
    }

    @GetMapping("/supply/{listingId}/image")
    @PreAuthorize("hasAuthority('marketplace:browse')")
    @Transactional(readOnly = true)
    public ResponseEntity<byte[]> getActiveSupplyPrimaryImage(@PathVariable Long listingId) {
        SupplyListing listing = supplyRepository.findById(listingId).orElse(null);
        if (listing == null || (listing.getStatus() != SupplyStatus.AVAILABLE
                && listing.getStatus() != SupplyStatus.PARTIALLY_ALLOCATED)) {
            return ResponseEntity.notFound().build();
        }
        List<SupplyListingImage> images = imageRepository.findByListingIdOrderBySortOrderAsc(listingId);
        if (images.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        SupplyListingImage primary = images.get(0);
        byte[] bytes = privateStorageService.loadFileBytes(primary.getStorageKey());
        String contentType = (primary.getContentType() != null && !primary.getContentType().isBlank())
                ? primary.getContentType()
                : "image/jpeg";
        String filename = (primary.getOriginalFileName() != null && !primary.getOriginalFileName().isBlank())
                ? primary.getOriginalFileName()
                : "supply-" + listingId + ".jpg";
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(contentType))
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + filename + "\"")
                .body(bytes);
    }

    @GetMapping("/requirements")
    public ResponseEntity<List<RequirementService.PublicRequirementSummary>> browseRequirements() {
        return ResponseEntity.ok(requirementService.listPublicOpenRequirements());
    }
}
