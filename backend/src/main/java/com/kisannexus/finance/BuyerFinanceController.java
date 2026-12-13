package com.kisannexus.finance;

import com.kisannexus.finance.FinanceDtos.*;
import com.kisannexus.security.AuthenticatedPrincipal;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/buyer/finance")
public class BuyerFinanceController {

    private final FinanceService financeService;

    public BuyerFinanceController(FinanceService financeService) {
        this.financeService = financeService;
    }

    @GetMapping("/payments")
    public ResponseEntity<List<PaymentDto>> listPayments(
            @AuthenticationPrincipal AuthenticatedPrincipal principal
    ) {
        return ResponseEntity.ok(financeService.listBuyerPayments(principal));
    }

    @GetMapping("/transactions")
    public ResponseEntity<TransactionPageDto> listTransactions(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(financeService.listBuyerTransactions(principal, page, size));
    }

    @PostMapping("/payments/initiate")
    public ResponseEntity<PaymentDto> initiatePayment(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @Valid @RequestBody InitiatePaymentRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(financeService.initiateBuyerPayment(principal, request));
    }

    @GetMapping("/invoices")
    public ResponseEntity<List<InvoiceDto>> listInvoices(
            @AuthenticationPrincipal AuthenticatedPrincipal principal
    ) {
        return ResponseEntity.ok(financeService.listBuyerInvoices(principal));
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
        return ResponseEntity.ok(financeService.listBuyerRefunds(principal));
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
        return ResponseEntity.ok(financeService.listBuyerDisputes(principal));
    }

    @PostMapping("/disputes")
    public ResponseEntity<FinancialDisputeDto> createDispute(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @Valid @RequestBody CreateFinancialDisputeRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(financeService.createDispute(principal, request));
    }
}
