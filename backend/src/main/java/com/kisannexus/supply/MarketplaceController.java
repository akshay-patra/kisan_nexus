package com.kisannexus.supply;

import com.kisannexus.requirements.RequirementService;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/marketplace")
public class MarketplaceController {

    private final SupplyService supplyService;
    private final RequirementService requirementService;

    public MarketplaceController(
            SupplyService supplyService,
            RequirementService requirementService
    ) {
        this.supplyService = supplyService;
        this.requirementService = requirementService;
    }

    @GetMapping("/supply")
    public ResponseEntity<List<SupplyService.PublicSupplySummary>> browseSupply() {
        return ResponseEntity.ok(supplyService.browsePublicMarketplace());
    }

    @GetMapping("/requirements")
    public ResponseEntity<List<RequirementService.PublicRequirementSummary>> browseRequirements() {
        return ResponseEntity.ok(requirementService.listPublicOpenRequirements());
    }
}
