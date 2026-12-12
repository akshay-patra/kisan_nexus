package com.kisannexus.requirements;

import com.kisannexus.security.AuthenticatedPrincipal;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/buyer/requirements")
public class BuyerRequirementController {

    private final RequirementService requirementService;

    public BuyerRequirementController(RequirementService requirementService) {
        this.requirementService = requirementService;
    }

    @PostMapping
    public ResponseEntity<RequirementService.BuyerRequirementResponse> create(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @Valid @RequestBody RequirementService.RequirementCreateRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(requirementService.createRequirement(principal, request));
    }

    @GetMapping
    public ResponseEntity<List<RequirementService.BuyerRequirementResponse>> listMine(
            @AuthenticationPrincipal AuthenticatedPrincipal principal
    ) {
        return ResponseEntity.ok(requirementService.listMyRequirements(principal));
    }

    @GetMapping("/{id}")
    public ResponseEntity<RequirementService.BuyerRequirementResponse> getMine(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(requirementService.getMyRequirement(principal, id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<RequirementService.BuyerRequirementResponse> updateMine(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long id,
            @Valid @RequestBody RequirementService.RequirementUpdateRequest request
    ) {
        return ResponseEntity.ok(requirementService.updateMyRequirement(principal, id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteMine(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long id
    ) {
        requirementService.deleteMyRequirement(principal, id);
        return ResponseEntity.noContent().build();
    }
}
