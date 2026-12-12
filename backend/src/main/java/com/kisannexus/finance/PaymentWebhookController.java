package com.kisannexus.finance;

import com.kisannexus.finance.FinanceDtos.PaymentDto;
import com.kisannexus.finance.FinanceDtos.PaymentWebhookRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tools.jackson.databind.ObjectMapper;

@RestController
@RequestMapping("/api/webhooks/payments")
public class PaymentWebhookController {

    private final FinanceService financeService;
    private final ObjectMapper objectMapper;

    public PaymentWebhookController(FinanceService financeService, ObjectMapper objectMapper) {
        this.financeService = financeService;
        this.objectMapper = objectMapper;
    }

    @PostMapping
    public ResponseEntity<PaymentDto> handleWebhook(
            @RequestHeader(value = "X-Payment-Signature", required = false) String signature,
            @RequestBody String rawPayload
    ) {
        PaymentWebhookRequest req = objectMapper.readValue(rawPayload, PaymentWebhookRequest.class);
        return ResponseEntity.ok(financeService.processSignedWebhook(rawPayload, signature, req));
    }
}
