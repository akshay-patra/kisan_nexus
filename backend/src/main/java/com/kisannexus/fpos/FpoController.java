package com.kisannexus.fpos;

import com.kisannexus.aggregation.AggregationService;
import com.kisannexus.security.AuthenticatedPrincipal;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/fpo")
public class FpoController {

    private final FpoService fpoService;
    private final AggregationService aggregationService;

    public FpoController(FpoService fpoService, AggregationService aggregationService) {
        this.fpoService = fpoService;
        this.aggregationService = aggregationService;
    }

    @GetMapping("/{fpoId}")
    public ResponseEntity<FpoService.FpoProfileResponse> getProfile(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long fpoId
    ) {
        return ResponseEntity.ok(fpoService.getFpoProfile(fpoId, principal));
    }

    @PutMapping("/{fpoId}")
    public ResponseEntity<FpoService.FpoProfileResponse> updateProfile(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long fpoId,
            @Valid @RequestBody FpoService.FpoUpdateRequest request
    ) {
        return ResponseEntity.ok(fpoService.updateFpoProfile(fpoId, request, principal));
    }

    @GetMapping("/{fpoId}/aggregations")
    public ResponseEntity<List<AggregationService.AggregationResponse>> listAggregations(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long fpoId
    ) {
        return ResponseEntity.ok(fpoService.listAggregations(fpoId, principal));
    }

    @PostMapping("/{fpoId}/aggregations")
    public ResponseEntity<AggregationService.AggregationResponse> createAggregation(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long fpoId,
            @Valid @RequestBody AggregationService.AggregationCreateRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(aggregationService.createAggregation(fpoId, request, principal));
    }

    @PostMapping("/aggregations/{aggregationId}/contributions")
    public ResponseEntity<AggregationService.ContributionResponse> addContribution(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long aggregationId,
            @Valid @RequestBody AggregationService.ContributionRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(aggregationService.addContributionForPrincipal(aggregationId, request, principal));
    }
}
