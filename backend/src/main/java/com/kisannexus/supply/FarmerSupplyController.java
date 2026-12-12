package com.kisannexus.supply;

import com.kisannexus.security.AuthenticatedPrincipal;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/farmer/supply")
public class FarmerSupplyController {

    private final SupplyService supplyService;

    public FarmerSupplyController(SupplyService supplyService) {
        this.supplyService = supplyService;
    }

    @PostMapping
    public ResponseEntity<SupplyService.FarmerSupplyResponse> create(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @Valid @RequestBody SupplyService.SupplyCreateRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(supplyService.createSupply(principal, request));
    }

    @GetMapping
    public ResponseEntity<List<SupplyService.FarmerSupplyResponse>> listMine(
            @AuthenticationPrincipal AuthenticatedPrincipal principal
    ) {
        return ResponseEntity.ok(supplyService.listMySupplies(principal));
    }

    @GetMapping("/{id}")
    public ResponseEntity<SupplyService.FarmerSupplyResponse> getMine(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(supplyService.getMySupply(principal, id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<SupplyService.FarmerSupplyResponse> updateMine(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long id,
            @Valid @RequestBody SupplyService.SupplyUpdateRequest request
    ) {
        return ResponseEntity.ok(supplyService.updateMySupply(principal, id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteMine(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long id
    ) {
        supplyService.deleteMySupply(principal, id);
        return ResponseEntity.noContent().build();
    }
}
