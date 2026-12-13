package com.kisannexus.buyers;

import com.kisannexus.buyers.dto.BuyerDashboardDtos.BuyerDashboardOverviewResponse;
import com.kisannexus.security.AuthenticatedPrincipal;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/buyer/dashboard")
public class BuyerDashboardController {

    private final BuyerDashboardService buyerDashboardService;

    public BuyerDashboardController(BuyerDashboardService buyerDashboardService) {
        this.buyerDashboardService = buyerDashboardService;
    }

    @GetMapping("/overview")
    public ResponseEntity<BuyerDashboardOverviewResponse> getOverview(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @RequestParam(defaultValue = "6M") String range
    ) {
        return ResponseEntity.ok(buyerDashboardService.getBuyerDashboardOverview(principal, range));
    }
}
