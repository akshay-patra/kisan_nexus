package com.kisannexus.buyers;

import com.kisannexus.security.AuthenticatedPrincipal;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/buyer/marketplace")
@Validated
public class BuyerMarketplaceController {

    private final BuyerMarketplaceService marketplaceService;

    public BuyerMarketplaceController(BuyerMarketplaceService marketplaceService) {
        this.marketplaceService = marketplaceService;
    }

    @GetMapping("/categories")
    @PreAuthorize("hasAuthority('marketplace:browse')")
    public ResponseEntity<List<String>> categories() {
        return ResponseEntity.ok(marketplaceService.categories());
    }

    @GetMapping("/suppliers")
    @PreAuthorize("hasAuthority('marketplace:browse')")
    public ResponseEntity<BuyerMarketplaceService.SupplierPage> suppliers(
            @RequestParam(required = false) @Size(max = 150) String q,
            @RequestParam(required = false) @Size(max = 120) String district,
            @RequestParam(required = false) @Size(max = 120) String state,
            @RequestParam(required = false) @Size(max = 150) String crop,
            @RequestParam(defaultValue = "false") boolean verifiedOnly,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "12") @Min(1) @Max(50) int size
    ) {
        return ResponseEntity.ok(marketplaceService.suppliers(
                q, district, state, crop, verifiedOnly, PageRequest.of(page, size)
        ));
    }

    @GetMapping("/supplies")
    @PreAuthorize("hasAuthority('marketplace:browse')")
    public ResponseEntity<BuyerMarketplaceService.MarketplacePage> search(
            @RequestParam(required = false) @Size(max = 150) String q,
            @RequestParam(required = false) @Size(max = 150) String category,
            @RequestParam(required = false) @Size(max = 120) String variety,
            @RequestParam(required = false) @Digits(integer = 10, fraction = 2) BigDecimal minPrice,
            @RequestParam(required = false) @Digits(integer = 10, fraction = 2) BigDecimal maxPrice,
            @RequestParam(required = false) @Digits(integer = 11, fraction = 3) BigDecimal minQuantity,
            @RequestParam(required = false) @Digits(integer = 11, fraction = 3) BigDecimal maxQuantity,
            @RequestParam(required = false) @Size(max = 120) String district,
            @RequestParam(required = false) @Size(max = 120) String state,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate harvestFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate harvestTo,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate availableFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate availableTo,
            @RequestParam(required = false) Boolean cameraEvidence,
            @RequestParam(required = false) Boolean locationEvidence,
            @RequestParam(required = false) Boolean physicallyInspected,
            @RequestParam(required = false) Boolean farmerVerified,
            @RequestParam(required = false) Boolean evidenceAccepted,
            @RequestParam(required = false) @Positive Long supplierId,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "12") @Min(1) @Max(50) int size,
            @RequestParam(defaultValue = "recent") String sort
    ) {
        validateRanges(minPrice, maxPrice, minQuantity, maxQuantity, harvestFrom, harvestTo, availableFrom, availableTo);
        Sort sortOrder = switch (sort) {
            case "priceAsc" -> Sort.by(Sort.Direction.ASC, "expectedPricePerUnit").and(Sort.by("id"));
            case "priceDesc" -> Sort.by(Sort.Direction.DESC, "expectedPricePerUnit").and(Sort.by("id"));
            case "quantityDesc" -> Sort.by(Sort.Direction.DESC, "marketplaceUnreservedQuantity").and(Sort.by("id"));
            case "harvestAsc" -> Sort.by(Sort.Direction.ASC, "harvestDate").and(Sort.by("id"));
            case "recent" -> Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by("id"));
            default -> throw new IllegalArgumentException("Unsupported marketplace sort");
        };
        return ResponseEntity.ok(marketplaceService.search(
                q, category, variety, minPrice, maxPrice, minQuantity, maxQuantity,
                district, state, harvestFrom, harvestTo, availableFrom, availableTo,
                cameraEvidence, locationEvidence, physicallyInspected, farmerVerified, evidenceAccepted,
                supplierId, PageRequest.of(page, size, sortOrder)
        ));
    }

    @GetMapping("/supplies/{listingId}")
    @PreAuthorize("hasAuthority('marketplace:browse')")
    public ResponseEntity<BuyerMarketplaceService.SupplyCard> detail(@PathVariable @Positive Long listingId) {
        return ResponseEntity.ok(marketplaceService.detail(listingId));
    }

    @GetMapping("/saved")
    @PreAuthorize("hasRole('BUYER')")
    public ResponseEntity<List<BuyerMarketplaceService.SupplyCard>> saved(
            @AuthenticationPrincipal AuthenticatedPrincipal principal
    ) {
        return ResponseEntity.ok(marketplaceService.saved(principal));
    }

    @PostMapping("/saved/{listingId}")
    @PreAuthorize("hasRole('BUYER')")
    public ResponseEntity<BuyerMarketplaceService.SupplyCard> save(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable @Positive Long listingId
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(marketplaceService.save(principal, listingId));
    }

    @DeleteMapping("/saved/{listingId}")
    @PreAuthorize("hasRole('BUYER')")
    public ResponseEntity<Map<String, String>> removeSaved(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable @Positive Long listingId
    ) {
        marketplaceService.removeSaved(principal, listingId);
        return ResponseEntity.ok(Map.of("message", "Saved product removed"));
    }

    private static void validateRanges(
            BigDecimal minPrice,
            BigDecimal maxPrice,
            BigDecimal minQuantity,
            BigDecimal maxQuantity,
            LocalDate harvestFrom,
            LocalDate harvestTo,
            LocalDate availableFrom,
            LocalDate availableTo
    ) {
        if (minPrice != null && minPrice.signum() < 0
                || maxPrice != null && maxPrice.signum() < 0
                || minQuantity != null && minQuantity.signum() < 0
                || maxQuantity != null && maxQuantity.signum() < 0) {
            throw new IllegalArgumentException("Price and quantity filters cannot be negative");
        }
        if (minPrice != null && maxPrice != null && minPrice.compareTo(maxPrice) > 0
                || minQuantity != null && maxQuantity != null && minQuantity.compareTo(maxQuantity) > 0
                || harvestFrom != null && harvestTo != null && harvestFrom.isAfter(harvestTo)
                || availableFrom != null && availableTo != null && availableFrom.isAfter(availableTo)) {
            throw new IllegalArgumentException("Marketplace filter range is invalid");
        }
    }
}
