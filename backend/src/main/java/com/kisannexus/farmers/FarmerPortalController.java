package com.kisannexus.farmers;

import com.kisannexus.farmers.dto.FarmerIntelligenceResponse;
import com.kisannexus.farmers.dto.FarmerPortalOverviewResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/farmer")
public class FarmerPortalController {

    private final FarmerPortalService farmerPortalService;

    public FarmerPortalController(FarmerPortalService farmerPortalService) {
        this.farmerPortalService = farmerPortalService;
    }

    @GetMapping("/dashboard")
    public ResponseEntity<FarmerPortalOverviewResponse> getDashboard(Authentication authentication) {
        return ResponseEntity.ok(farmerPortalService.getDashboardOverview(authentication));
    }

    @GetMapping("/intelligence")
    public ResponseEntity<FarmerIntelligenceResponse> getIntelligence(Authentication authentication) {
        return ResponseEntity.ok(farmerPortalService.getIntelligence(authentication));
    }
}
