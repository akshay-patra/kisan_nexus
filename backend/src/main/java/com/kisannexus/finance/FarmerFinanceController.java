package com.kisannexus.finance;

import com.kisannexus.finance.FinanceDtos.*;
import com.kisannexus.security.AuthenticatedPrincipal;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/farmer/finance")
public class FarmerFinanceController {

    private final FinanceService financeService;

    public FarmerFinanceController(FinanceService financeService) {
        this.financeService = financeService;
    }

    @GetMapping("/earnings")
    public ResponseEntity<EarningsOverviewDto> earningsOverview(
            @AuthenticationPrincipal AuthenticatedPrincipal principal
    ) {
        return ResponseEntity.ok(financeService.getFarmerEarningsOverview(principal));
    }

    @GetMapping("/payments")
    public ResponseEntity<List<PaymentDto>> listPayments(
            @AuthenticationPrincipal AuthenticatedPrincipal principal
    ) {
        return ResponseEntity.ok(financeService.listFarmerPayments(principal));
    }

    @GetMapping("/settlements")
    public ResponseEntity<SettlementSummaryDto> listSettlements(
            @AuthenticationPrincipal AuthenticatedPrincipal principal
    ) {
        return ResponseEntity.ok(financeService.getFarmerSettlements(principal));
    }

    @PostMapping("/settlements")
    public ResponseEntity<SettlementDto> requestSettlement(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @Valid @RequestBody RequestSettlementRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(financeService.requestSettlement(principal, request));
    }

    @GetMapping("/transactions")
    public ResponseEntity<TransactionPageDto> listTransactions(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(financeService.listFarmerTransactions(principal, page, size));
    }

    @GetMapping(value = "/transactions/export", produces = "text/csv")
    public ResponseEntity<String> exportTransactionsCsv(
            @AuthenticationPrincipal AuthenticatedPrincipal principal
    ) {
        String csv = financeService.exportFarmerTransactionsCsv(principal);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"kisan-nexus-statement.csv\"")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(csv);
    }

    @GetMapping("/invoices")
    public ResponseEntity<List<InvoiceDto>> listInvoices(
            @AuthenticationPrincipal AuthenticatedPrincipal principal
    ) {
        return ResponseEntity.ok(financeService.listFarmerInvoices(principal));
    }

    @PostMapping("/invoices/order/{orderId}")
    public ResponseEntity<InvoiceDto> generateOrderInvoice(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long orderId
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(financeService.generateOrderInvoice(principal, orderId));
    }

    @GetMapping("/refunds")
    public ResponseEntity<List<RefundDto>> listRefunds(
            @AuthenticationPrincipal AuthenticatedPrincipal principal
    ) {
        return ResponseEntity.ok(financeService.listFarmerRefunds(principal));
    }

    @PostMapping("/refunds")
    public ResponseEntity<RefundDto> requestRefund(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @Valid @RequestBody CreateRefundRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(financeService.requestRefund(principal, request));
    }

    @GetMapping("/disputes")
    public ResponseEntity<List<FinancialDisputeDto>> listDisputes(
            @AuthenticationPrincipal AuthenticatedPrincipal principal
    ) {
        return ResponseEntity.ok(financeService.listFarmerDisputes(principal));
    }

    @PostMapping("/disputes")
    public ResponseEntity<FinancialDisputeDto> createDispute(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @Valid @RequestBody CreateFinancialDisputeRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(financeService.createDispute(principal, request));
    }

    @GetMapping("/payout-accounts")
    public ResponseEntity<List<PayoutAccountDto>> listPayoutAccounts(
            @AuthenticationPrincipal AuthenticatedPrincipal principal
    ) {
        return ResponseEntity.ok(financeService.listFarmerPayoutAccounts(principal));
    }

    @PostMapping("/payout-accounts")
    public ResponseEntity<PayoutAccountDto> savePayoutAccount(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @Valid @RequestBody SavePayoutAccountRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(financeService.saveFarmerPayoutAccount(principal, request));
    }
}
