package com.kisannexus.finance;

import com.kisannexus.finance.FinanceDtos.*;
import com.kisannexus.security.AuthenticatedPrincipal;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/finance")
public class AdminFinanceController {

    private final FinanceService financeService;

    public AdminFinanceController(FinanceService financeService) {
        this.financeService = financeService;
    }

    @GetMapping("/fee-config")
    public ResponseEntity<PlatformFeeConfigDto> getFeeConfig() {
        return ResponseEntity.ok(financeService.getPlatformFeeConfig());
    }

    @PutMapping("/fee-config")
    public ResponseEntity<PlatformFeeConfigDto> updateFeeConfig(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @Valid @RequestBody UpdatePlatformFeeConfigRequest request
    ) {
        return ResponseEntity.ok(financeService.updatePlatformFeeConfig(principal, request));
    }

    @PatchMapping("/refunds/{refundId}")
    public ResponseEntity<RefundDto> decideRefund(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long refundId,
            @Valid @RequestBody AdminRefundDecisionRequest request
    ) {
        return ResponseEntity.ok(financeService.decideRefund(principal, refundId, request));
    }

    @PatchMapping("/settlements/{settlementId}")
    public ResponseEntity<SettlementDto> updateSettlement(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long settlementId,
            @Valid @RequestBody AdminSettlementUpdateRequest request
    ) {
        return ResponseEntity.ok(financeService.updateSettlementStatus(principal, settlementId, request));
    }

    @PatchMapping("/disputes/{disputeId}")
    public ResponseEntity<FinancialDisputeDto> decideDispute(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long disputeId,
            @Valid @RequestBody AdminDisputeDecisionRequest request
    ) {
        return ResponseEntity.ok(financeService.decideDispute(principal, disputeId, request));
    }

    @PatchMapping("/payout-accounts/{accountId}/verify")
    public ResponseEntity<PayoutAccountDto> verifyPayoutAccount(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long accountId,
            @Valid @RequestBody AdminPayoutVerifyRequest request
    ) {
        return ResponseEntity.ok(financeService.verifyPayoutAccount(principal, accountId, request));
    }
}
