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
    private final FpoHybridNetworkService hybridNetworkService;

    public FpoController(
            FpoService fpoService,
            AggregationService aggregationService,
            FpoHybridNetworkService hybridNetworkService
    ) {
        this.fpoService = fpoService;
        this.aggregationService = aggregationService;
        this.hybridNetworkService = hybridNetworkService;
    }

    @GetMapping("/my-dashboard")
    public ResponseEntity<FpoHybridNetworkService.FpoDashboardDto> myDashboard(
            @AuthenticationPrincipal AuthenticatedPrincipal principal
    ) {
        return ResponseEntity.ok(hybridNetworkService.getMyFpoDashboard(principal));
    }

    @GetMapping("/network/discover")
    public ResponseEntity<List<FpoHybridNetworkService.NetworkFpoCardDto>> discoverFpos(
            @AuthenticationPrincipal AuthenticatedPrincipal principal
    ) {
        return ResponseEntity.ok(hybridNetworkService.discoverNetworkFpos(principal));
    }

    @PostMapping("/network/collaborations")
    public ResponseEntity<FpoHybridNetworkService.CollaborationDto> requestCollaboration(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @Valid @RequestBody FpoHybridNetworkService.CreateCollaborationRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(hybridNetworkService.requestCollaboration(principal, request));
    }

    @PostMapping("/network/collaborations/{collabId}/respond")
    public ResponseEntity<FpoHybridNetworkService.CollaborationDto> respondCollaboration(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long collabId,
            @Valid @RequestBody FpoHybridNetworkService.RespondCollaborationRequest request
    ) {
        return ResponseEntity.ok(hybridNetworkService.respondToCollaboration(principal, collabId, request));
    }

    @PostMapping("/network/collaborations/{collabId}/revoke")
    public ResponseEntity<FpoHybridNetworkService.CollaborationDto> revokeCollaboration(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long collabId
    ) {
        return ResponseEntity.ok(hybridNetworkService.revokeCollaboration(principal, collabId));
    }

    @GetMapping("/network/opportunities")
    public ResponseEntity<List<FpoHybridNetworkService.SharedOpportunityDto>> listVisibleOpportunities(
            @AuthenticationPrincipal AuthenticatedPrincipal principal
    ) {
        return ResponseEntity.ok(hybridNetworkService.listVisibleOpportunitiesForCaller(principal));
    }

    @PostMapping("/network/opportunities")
    public ResponseEntity<FpoHybridNetworkService.SharedOpportunityDto> publishOpportunity(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @Valid @RequestBody FpoHybridNetworkService.CreateSharedOpportunityRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(hybridNetworkService.publishOpportunity(principal, request));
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
