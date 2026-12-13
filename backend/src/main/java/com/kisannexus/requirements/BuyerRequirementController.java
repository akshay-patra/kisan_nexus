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
    private final BuyerRequirementStage6Service stage6Service;

    public BuyerRequirementController(
            RequirementService requirementService,
            BuyerRequirementStage6Service stage6Service
    ) {
        this.requirementService = requirementService;
        this.stage6Service = stage6Service;
    }

    @GetMapping("/catalog")
    public ResponseEntity<List<BuyerRequirementStage6Service.ProductOptionDto>> productCatalog(
            @AuthenticationPrincipal AuthenticatedPrincipal principal
    ) {
        return ResponseEntity.ok(stage6Service.productCatalog(principal));
    }

    @PostMapping("/drafts")
    public ResponseEntity<BuyerRequirementStage6Service.RequirementDetailsDto> createDraft(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @Valid @RequestBody BuyerRequirementStage6Service.RequirementDraftRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(stage6Service.createDraft(principal, request));
    }

    @GetMapping("/search")
    public ResponseEntity<BuyerRequirementStage6Service.PageResult<BuyerRequirementStage6Service.RequirementListItemDto>> search(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "ALL") String status,
            @RequestParam(defaultValue = "NEWEST") String sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        return ResponseEntity.ok(stage6Service.search(principal, q, status, sort, page, size));
    }

    @GetMapping("/performance")
    public ResponseEntity<BuyerRequirementStage6Service.RequirementPerformanceDto> performance(
            @AuthenticationPrincipal AuthenticatedPrincipal principal
    ) {
        return ResponseEntity.ok(stage6Service.performance(principal));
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

    @GetMapping("/{id}/stage6")
    public ResponseEntity<BuyerRequirementStage6Service.RequirementDetailsDto> getStage6Details(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(stage6Service.getDetails(principal, id));
    }

    @GetMapping("/{id}/matches")
    public ResponseEntity<List<BuyerRequirementStage6Service.RequirementMatchDto>> matches(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(stage6Service.findMatches(principal, id));
    }

    @PutMapping("/{id}/stage6")
    public ResponseEntity<BuyerRequirementStage6Service.RequirementDetailsDto> updateStage6(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long id,
            @Valid @RequestBody BuyerRequirementStage6Service.RequirementDraftRequest request
    ) {
        return ResponseEntity.ok(stage6Service.updateStage6(principal, id, request));
    }

    @PatchMapping("/{id}/publish")
    public ResponseEntity<BuyerRequirementStage6Service.RequirementDetailsDto> publish(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(stage6Service.publish(principal, id));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<BuyerRequirementStage6Service.RequirementDetailsDto> updateStatus(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long id,
            @RequestBody BuyerRequirementStage6Service.StatusUpdateRequest request
    ) {
        return ResponseEntity.ok(stage6Service.updateStatus(principal, id, request));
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
