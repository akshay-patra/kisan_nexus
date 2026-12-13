package com.kisannexus.buyers;

import com.kisannexus.security.AuthenticatedPrincipal;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/buyer/stage9/suppliers")
@Validated
public class BuyerSupplierNetworkController {

    private final BuyerSupplierNetworkService service;

    public BuyerSupplierNetworkController(BuyerSupplierNetworkService service) {
        this.service = service;
    }

    @GetMapping("/preferred")
    @PreAuthorize("hasRole('BUYER')")
    public ResponseEntity<List<BuyerSupplierNetworkService.PreferredSupplierDto>> listPreferred(
            @AuthenticationPrincipal AuthenticatedPrincipal principal
    ) {
        return ResponseEntity.ok(service.listPreferredSuppliers(principal));
    }

    @PostMapping("/preferred/{farmerId}")
    @PreAuthorize("hasRole('BUYER')")
    public ResponseEntity<BuyerSupplierNetworkService.PreferredSupplierDto> addPreferred(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable @Positive Long farmerId
    ) {
        return ResponseEntity.ok(service.addPreferredSupplier(principal, farmerId));
    }

    @DeleteMapping("/preferred/{farmerId}")
    @PreAuthorize("hasRole('BUYER')")
    public ResponseEntity<Map<String, Boolean>> removePreferred(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable @Positive Long farmerId
    ) {
        service.removePreferredSupplier(principal, farmerId);
        return ResponseEntity.ok(Map.of("removed", true));
    }

    @GetMapping("/performance")
    @PreAuthorize("hasRole('BUYER')")
    public ResponseEntity<List<BuyerSupplierNetworkService.SupplierPerformanceDto>> performance(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) @Size(max = 150) String crop
    ) {
        return ResponseEntity.ok(service.supplierPerformance(principal, from, to, crop));
    }
}
