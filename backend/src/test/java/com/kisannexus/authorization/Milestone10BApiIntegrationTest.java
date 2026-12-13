package com.kisannexus.authorization;

import com.kisannexus.buyers.Buyer;
import com.kisannexus.buyers.BuyerRepository;
import com.kisannexus.common.enums.*;
import com.kisannexus.common.exception.ErrorResponse;
import com.kisannexus.common.exception.GlobalExceptionHandler;
import com.kisannexus.communication.ConversationMessageRepository;
import com.kisannexus.communication.SupportTicketMessage;
import com.kisannexus.communication.SupportTicketMessageRepository;
import com.kisannexus.farmers.Farmer;
import com.kisannexus.farmers.FarmerRepository;
import com.kisannexus.finance.Payment;
import com.kisannexus.finance.PaymentRepository;
import com.kisannexus.finance.RefundRepository;
import com.kisannexus.finance.SettlementRepository;
import com.kisannexus.orders.Order;
import com.kisannexus.orders.OrderItem;
import com.kisannexus.orders.OrderItemRepository;
import com.kisannexus.orders.OrderRepository;
import com.kisannexus.products.Product;
import com.kisannexus.products.ProductRepository;
import com.kisannexus.security.AuthorityResolver;
import com.kisannexus.security.JwtService;
import com.kisannexus.supply.SupplyListing;
import com.kisannexus.supply.SupplyRepository;
import com.kisannexus.users.RoleAccount;
import com.kisannexus.users.RoleAccountRepository;
import com.kisannexus.users.User;
import com.kisannexus.users.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class Milestone10BApiIntegrationTest {

    private static final AtomicLong SEQ = new AtomicLong(9660000000L);
    private static final byte[] VALID_PDF_BYTES = "%PDF-1.4\n1 0 obj\n<<>>\nendobj\n".getBytes(StandardCharsets.UTF_8);

    @Autowired private WebApplicationContext context;
    @Autowired private UserRepository userRepository;
    @Autowired private RoleAccountRepository roleAccountRepository;
    @Autowired private FarmerRepository farmerRepository;
    @Autowired private BuyerRepository buyerRepository;
    @Autowired private ProductRepository productRepository;
    @Autowired private SupplyRepository supplyRepository;
    @Autowired private OrderRepository orderRepository;
    @Autowired private OrderItemRepository orderItemRepository;
    @Autowired private PaymentRepository paymentRepository;
    @Autowired private SettlementRepository settlementRepository;
    @Autowired private RefundRepository refundRepository;
    @Autowired private ConversationMessageRepository conversationMessageRepository;
    @Autowired private SupportTicketMessageRepository supportTicketMessageRepository;
    @Autowired private GlobalExceptionHandler globalExceptionHandler;
    @Autowired private JwtService jwtService;
    @Autowired private AuthorityResolver authorityResolver;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private ObjectMapper objectMapper;

    private MockMvc mockMvc;

    @BeforeEach
    void setup() {
        this.mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @Test
    void task10B1_10B2_csvExportAuthAndStage89Idempotency() throws Exception {
        TestBundle b = createBundle("10B12");

        // Unauthenticated CSV export rejected -> 401
        mockMvc.perform(get("/api/farmer/finance/transactions/export"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

        // Wrong role (BUYER) rejected -> 403
        mockMvc.perform(get("/api/farmer/finance/transactions/export")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + b.buyerToken()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        // Authorized farmer receives CSV with headers
        MvcResult csvRes = mockMvc.perform(get("/api/farmer/finance/transactions/export")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + b.farmerAToken()))
                .andExpect(status().isOk())
                .andReturn();
        assertTrue(csvRes.getResponse().getContentAsString().contains("TransactionRef,OrderNumber,Category"));

        // Stage 8 Settlement idempotency prevents duplicate rows
        long settlementsBefore = settlementRepository.count();
        String stlPayload = """
                {"orderId":%d,"periodLabel":"Dec 2026","idempotencyKey":"idem-10b-stl-1"}
                """.formatted(b.deliveredOrder().getId());

        MvcResult stl1 = mockMvc.perform(post("/api/farmer/finance/settlements")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + b.farmerAToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(stlPayload))
                .andExpect(status().isCreated())
                .andReturn();
        MvcResult stl2 = mockMvc.perform(post("/api/farmer/finance/settlements")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + b.farmerAToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(stlPayload))
                .andExpect(status().isCreated())
                .andReturn();
        assertEquals(
                objectMapper.readTree(stl1.getResponse().getContentAsString()).get("id").asLong(),
                objectMapper.readTree(stl2.getResponse().getContentAsString()).get("id").asLong()
        );
        assertEquals(settlementsBefore + 1, settlementRepository.count());

        // Stage 8 Refund idempotency prevents duplicate rows
        long refundsBefore = refundRepository.count();
        String refPayload = """
                {"paymentId":%d,"refundAmount":100.00,"reason":"Quality allowance","idempotencyKey":"idem-10b-ref-1"}
                """.formatted(b.payment().getId());

        MvcResult ref1 = mockMvc.perform(post("/api/farmer/finance/refunds")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + b.farmerAToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(refPayload))
                .andExpect(status().isCreated())
                .andReturn();
        MvcResult ref2 = mockMvc.perform(post("/api/farmer/finance/refunds")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + b.farmerAToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(refPayload))
                .andExpect(status().isCreated())
                .andReturn();
        assertEquals(
                objectMapper.readTree(ref1.getResponse().getContentAsString()).get("id").asLong(),
                objectMapper.readTree(ref2.getResponse().getContentAsString()).get("id").asLong()
        );
        assertEquals(refundsBefore + 1, refundRepository.count());

        // Stage 9 Message idempotency prevents duplicate rows
        MvcResult convRes = mockMvc.perform(post("/api/farmer/stage9/conversations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + b.farmerAToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"counterpartyId":%d,"orderId":%d,"subject":"Idempotency check"}
                                """.formatted(b.buyer().getId(), b.confirmedOrder().getId())))
                .andExpect(status().isCreated())
                .andReturn();
        long convId = objectMapper.readTree(convRes.getResponse().getContentAsString()).get("id").asLong();

        long msgBefore = conversationMessageRepository.count();
        String msgPayload = """
                {"body":"Duplicate-safe message","idempotencyKey":"idem-10b-msg-1"}
                """;
        MvcResult msg1 = mockMvc.perform(post("/api/farmer/stage9/conversations/" + convId + "/messages")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + b.farmerAToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(msgPayload))
                .andExpect(status().isCreated())
                .andReturn();
        MvcResult msg2 = mockMvc.perform(post("/api/farmer/stage9/conversations/" + convId + "/messages")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + b.farmerAToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(msgPayload))
                .andExpect(status().isCreated())
                .andReturn();
        assertEquals(
                objectMapper.readTree(msg1.getResponse().getContentAsString()).get("id").asLong(),
                objectMapper.readTree(msg2.getResponse().getContentAsString()).get("id").asLong()
        );
        assertEquals(msgBefore + 1, conversationMessageRepository.count());
    }

    @Test
    void task10B3_10B4_orderIssueCategoriesAndQualityGradeValidation() throws Exception {
        TestBundle b = createBundle("10B34");

        // Aligned backend OrderIssueCategory values accepted
        for (String cat : List.of("MISSING_QUANTITY", "DAMAGED_PRODUCE", "QUALITY_MISMATCH", "INCORRECT_PRODUCT", "CANCELLATION_REQUEST")) {
            mockMvc.perform(post("/api/farmer/stage7/orders/" + b.confirmedOrder().getId() + "/issues")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + b.farmerAToken())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"category":"%s","description":"Valid issue category test"}
                                    """.formatted(cat)))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.category").value(cat));
        }

        // Legacy mismatched category values rejected cleanly with structured 400
        for (String invalidCat : List.of("QUANTITY_SHORTAGE", "QUALITY_ISSUE", "BUYER_UNAVAILABLE", "DAMAGED_GOODS")) {
            mockMvc.perform(post("/api/farmer/stage7/orders/" + b.confirmedOrder().getId() + "/issues")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + b.farmerAToken())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"category":"%s","description":"Should fail enum validation"}
                                    """.formatted(invalidCat)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.code").value("INVALID_REQUEST_PAYLOAD"))
                    .andExpect(jsonPath("$.message", not(containsString("com.kisannexus"))));
        }

        // QualityGrade: A/B/C accepted; PREMIUM rejected with structured 400
        mockMvc.perform(put("/api/farmer/stage7/orders/" + b.confirmedOrder().getId() + "/preparation")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + b.farmerAToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"preparedQuantity":40.0,"qualityGradeConfirmed":"B","preparationStatus":"IN_PROGRESS"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.preparation.qualityGradeConfirmed").value("B"));

        mockMvc.perform(put("/api/farmer/stage7/orders/" + b.confirmedOrder().getId() + "/preparation")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + b.farmerAToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"preparedQuantity":40.0,"qualityGradeConfirmed":"PREMIUM","preparationStatus":"IN_PROGRESS"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST_PAYLOAD"));
    }

    @Test
    void task10B5_pdfUploadAndAuthorizedRetrievalAcrossDeliveryIssueChatAndTicket() throws Exception {
        TestBundle b = createBundle("10B5");

        // Schedule pickup so shipment exists
        mockMvc.perform(put("/api/farmer/stage7/orders/" + b.confirmedOrder().getId() + "/pickup")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + b.farmerAToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"plannedPickupAt":"%s","pickupWindow":"09:00-11:00"}
                                """.formatted(Instant.now().plusSeconds(3600))))
                .andExpect(status().isOk());

        MockMultipartFile spoofedPdf = new MockMultipartFile(
                "proofFile", "spoof.pdf", "application/pdf", "<script>alert(1)</script>".getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(multipart("/api/farmer/stage7/orders/" + b.confirmedOrder().getId() + "/milestones")
                        .file(spoofedPdf)
                        .param("eventType", "DELIVERED")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + b.farmerAToken()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));

        MockMultipartFile validDeliveryPdf = new MockMultipartFile(
                "proofFile", "pod.pdf", "application/pdf", VALID_PDF_BYTES);
        mockMvc.perform(multipart("/api/farmer/stage7/orders/" + b.confirmedOrder().getId() + "/milestones")
                        .file(validDeliveryPdf)
                        .param("eventType", "DELIVERED")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + b.farmerAToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.shipment.hasDeliveryProof").value(true));

        // Delivery proof authorized download -> 200 OK (Farmer + Buyer), outsider Farmer B -> 403, unauth -> 401
        mockMvc.perform(get("/api/farmer/stage7/orders/" + b.confirmedOrder().getId() + "/delivery-proof")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + b.farmerAToken()))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(content().bytes(VALID_PDF_BYTES));

        mockMvc.perform(get("/api/buyer/stage7/orders/" + b.confirmedOrder().getId() + "/delivery-proof")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + b.buyerToken()))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF));

        mockMvc.perform(get("/api/farmer/stage7/orders/" + b.confirmedOrder().getId() + "/delivery-proof")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + b.buyerToken()))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/farmer/stage7/orders/" + b.confirmedOrder().getId() + "/delivery-proof")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + b.farmerBToken()))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/farmer/stage7/orders/" + b.confirmedOrder().getId() + "/delivery-proof"))
                .andExpect(status().isUnauthorized());

        // Order Issue PDF evidence upload & retrieval
        MockMultipartFile validIssuePdf = new MockMultipartFile(
                "evidenceFile", "damage-report.pdf", "application/pdf", VALID_PDF_BYTES);
        MvcResult issueRes = mockMvc.perform(multipart("/api/farmer/stage7/orders/" + b.confirmedOrder().getId() + "/issues")
                        .file(validIssuePdf)
                        .param("category", "DAMAGED_PRODUCE")
                        .param("description", "Crate moisture damage documented in PDF")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + b.farmerAToken()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.hasEvidence").value(true))
                .andReturn();
        long issueId = objectMapper.readTree(issueRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(get("/api/farmer/stage7/issues/" + issueId + "/evidence")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + b.farmerAToken()))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(content().bytes(VALID_PDF_BYTES));

        mockMvc.perform(get("/api/farmer/stage7/issues/" + issueId + "/evidence")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + b.farmerBToken()))
                .andExpect(status().isForbidden());

        // Missing issue evidence -> 404
        MvcResult noEvIssue = mockMvc.perform(post("/api/farmer/stage7/orders/" + b.confirmedOrder().getId() + "/issues")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + b.farmerAToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"category":"OTHER","description":"Issue without attachment"}
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        long noEvId = objectMapper.readTree(noEvIssue.getResponse().getContentAsString()).get("id").asLong();
        mockMvc.perform(get("/api/farmer/stage7/issues/" + noEvId + "/evidence")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + b.farmerAToken()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));

        // Chat message PDF attachment + path-traversal name sanitization + authorized download
        MvcResult convRes = mockMvc.perform(post("/api/farmer/stage9/conversations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + b.farmerAToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"counterpartyId":%d,"subject":"PDF Attachment"}
                                """.formatted(b.buyer().getId())))
                .andExpect(status().isCreated())
                .andReturn();
        long convId = objectMapper.readTree(convRes.getResponse().getContentAsString()).get("id").asLong();

        MockMultipartFile chatPdf = new MockMultipartFile(
                "attachment", "../evil/contract.pdf", "application/pdf", VALID_PDF_BYTES);
        MvcResult chatMsgRes = mockMvc.perform(multipart("/api/farmer/stage9/conversations/" + convId + "/messages")
                        .file(chatPdf)
                        .param("body", "Attached dispatch note")
                        .param("idempotencyKey", "idem-chat-pdf-1")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + b.farmerAToken()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.hasAttachment").value(true))
                .andExpect(jsonPath("$.attachmentName").value("contract.pdf"))
                .andReturn();
        long chatMsgId = objectMapper.readTree(chatMsgRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(get("/api/farmer/stage9/messages/" + chatMsgId + "/attachment")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + b.farmerAToken()))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(content().bytes(VALID_PDF_BYTES));

        mockMvc.perform(get("/api/buyer/stage9/messages/" + chatMsgId + "/attachment")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + b.buyerToken()))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF));

        mockMvc.perform(get("/api/farmer/stage9/messages/" + chatMsgId + "/attachment")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + b.farmerBToken()))
                .andExpect(status().isForbidden());

        // Support ticket reply PDF attachment + authorized download
        MvcResult tktRes = mockMvc.perform(post("/api/farmer/stage9/tickets")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + b.farmerAToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"category":"DELIVERY","relatedOrderId":%d,"subject":"Attach invoice","description":"See reply"}
                                """.formatted(b.confirmedOrder().getId())))
                .andExpect(status().isCreated())
                .andReturn();
        long ticketId = objectMapper.readTree(tktRes.getResponse().getContentAsString()).get("id").asLong();

        MockMultipartFile tktPdf = new MockMultipartFile(
                "attachment", "weighbridge-slip.pdf", "application/pdf", VALID_PDF_BYTES);
        mockMvc.perform(multipart("/api/farmer/stage9/tickets/" + ticketId + "/reply")
                        .file(tktPdf)
                        .param("message", "Attached weighbridge slip PDF")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + b.farmerAToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.messages[0].hasAttachment").value(true))
                .andExpect(jsonPath("$.messages[0].attachmentName").value("weighbridge-slip.pdf"));

        List<SupportTicketMessage> tktMsgs = supportTicketMessageRepository.findByTicketIdOrderByCreatedAtAsc(ticketId);
        assertEquals(1, tktMsgs.size());
        long tktMsgId = tktMsgs.get(0).getId();

        mockMvc.perform(get("/api/farmer/stage9/tickets/messages/" + tktMsgId + "/attachment")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + b.farmerAToken()))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(content().bytes(VALID_PDF_BYTES));

        mockMvc.perform(get("/api/farmer/stage9/tickets/messages/" + tktMsgId + "/attachment")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + b.farmerBToken()))
                .andExpect(status().isForbidden());
    }

    @Test
    void task10B6_standardizedErrorResponsesAcrossValidationMalformedNotFoundAndOversize() throws Exception {
        TestBundle b = createBundle("10B6");

        // 1. Bean validation failure returns fieldErrors map + timestamp + status + code + path
        mockMvc.perform(post("/api/farmer/stage9/tickets")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + b.farmerAToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"category":"","subject":"","description":""}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.path").value("/api/farmer/stage9/tickets"))
                .andExpect(jsonPath("$.timestamp").isNotEmpty())
                .andExpect(jsonPath("$.fieldErrors.subject").isNotEmpty())
                .andExpect(jsonPath("$.fieldErrors.description").isNotEmpty());

        // 2. Malformed JSON -> 400 INVALID_REQUEST_PAYLOAD without leaking Jackson internals
        mockMvc.perform(post("/api/farmer/stage9/tickets")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + b.farmerAToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{broken-json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST_PAYLOAD"))
                .andExpect(jsonPath("$.message", not(containsString("Exception"))));

        // 3. Path variable type mismatch -> 400 INVALID_PARAMETER
        mockMvc.perform(get("/api/farmer/stage7/orders/not-a-number")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + b.farmerAToken()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"));

        // 4. Missing attachment -> 404 NOT_FOUND
        mockMvc.perform(get("/api/farmer/stage7/issues/99999999/evidence")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + b.farmerAToken()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));

        // 5. Direct GlobalExceptionHandler verification for 413 MaxUploadSizeExceeded & 500 Internal Error sanitization
        MockHttpServletRequest req = new MockHttpServletRequest("POST", "/api/farmer/stage7/orders/1/milestones");
        ResponseEntity<ErrorResponse> oversizeResp = globalExceptionHandler.handleMaxUploadSizeExceeded(
                new MaxUploadSizeExceededException(6_291_456L), req);
        assertEquals(413, oversizeResp.getStatusCode().value());
        assertNotNull(oversizeResp.getBody());
        assertEquals("PAYLOAD_TOO_LARGE", oversizeResp.getBody().getCode());

        ResponseEntity<ErrorResponse> err500 = globalExceptionHandler.handleUnexpectedException(
                new RuntimeException("jdbc:postgresql://secret-internal-host/prod password=leaked"), req);
        assertEquals(500, err500.getStatusCode().value());
        assertNotNull(err500.getBody());
        assertEquals("INTERNAL_ERROR", err500.getBody().getCode());
        assertFalse(err500.getBody().getMessage().contains("secret-internal-host"));
        assertFalse(err500.getBody().getMessage().contains("leaked"));
    }

    private TestBundle createBundle(String prefix) {
        Product product = new Product();
        product.setName(prefix + "-Produce-" + System.nanoTime());
        product.setCategory("Vegetables");
        product.setBaseUnit(QuantityUnit.KG);
        product.setActive(true);
        product = productRepository.save(product);

        User uFA = createUser(prefix + " Farmer A");
        RoleAccount raFA = createRole(uFA, UserRole.FARMER);
        Farmer fA = createFarmer(raFA, "Nashik");

        User uFB = createUser(prefix + " Farmer B");
        RoleAccount raFB = createRole(uFB, UserRole.FARMER);
        createFarmer(raFB, "Pune");

        User uBA = createUser(prefix + " Buyer A");
        RoleAccount raBA = createRole(uBA, UserRole.BUYER);
        Buyer bA = createBuyer(raBA, prefix + " Agro Buyer");

        SupplyListing supplyA = new SupplyListing();
        supplyA.setFarmer(fA);
        supplyA.setProduct(product);
        supplyA.setQuantityAvailable(new BigDecimal("200.000"));
        supplyA.setQuantityReserved(BigDecimal.ZERO);
        supplyA.setUnit(QuantityUnit.KG);
        supplyA.setExpectedPricePerUnit(new BigDecimal("40.00"));
        supplyA.setQuality(QualityGrade.A);
        supplyA.setLocation("Nashik");
        supplyA.setAvailableFrom(LocalDate.now());
        supplyA.setAvailableUntil(LocalDate.now().plusDays(15));
        supplyA.setStatus(SupplyStatus.AVAILABLE);
        supplyA.setVerificationStatus(SupplyEvidenceStatus.EVIDENCE_ACCEPTED);
        supplyA.setVerifiedAt(Instant.now());
        supplyA = supplyRepository.save(supplyA);

        Order confirmed = createOrder(bA, supplyA, product, OrderStatus.CONFIRMED);
        Order delivered = createOrder(bA, supplyA, product, OrderStatus.DELIVERED);

        Payment payment = new Payment();
        payment.setPaymentReference("PAY-10B-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        payment.setOrder(delivered);
        payment.setFarmer(fA);
        payment.setBuyer(bA);
        payment.setGrossOrderAmount(new BigDecimal("1600.00"));
        payment.setPaymentAmount(new BigDecimal("1600.00"));
        payment.setCurrency("INR");
        payment.setStatus(PaymentStatus.SUCCESSFUL);
        payment = paymentRepository.save(payment);

        return new TestBundle(
                fA, bA, confirmed, delivered, payment,
                token(uFA, raFA), token(uFB, raFB), token(uBA, raBA)
        );
    }

    private User createUser(String name) {
        long n = SEQ.incrementAndGet();
        User u = new User();
        u.setFullName(name);
        u.setMobileNumber("+91" + n);
        u.setEmail("m10b." + n + "@example.com");
        u.setEmailVerified(true);
        u.setMobileVerified(true);
        u.setPasswordHash(passwordEncoder.encode("StrongPass#2026"));
        u.setIdentityStatus(IdentityStatus.ACTIVE);
        return userRepository.save(u);
    }

    private RoleAccount createRole(User u, UserRole role) {
        RoleAccount ra = new RoleAccount();
        ra.setUser(u);
        ra.setRole(role);
        ra.setRoleStatus(RoleStatus.ACTIVE);
        ra.setEmail(u.getEmail());
        ra.setEmailVerified(true);
        ra.setProfileCompleted(true);
        return roleAccountRepository.save(ra);
    }

    private Farmer createFarmer(RoleAccount ra, String location) {
        Farmer f = new Farmer();
        f.setRoleAccount(ra);
        f.setFarmLocation(location);
        f.setVerificationStatus(VerificationStatus.VERIFIED);
        return farmerRepository.save(f);
    }

    private Buyer createBuyer(RoleAccount ra, String org) {
        Buyer b = new Buyer();
        b.setRoleAccount(ra);
        b.setName(org);
        b.setOrganizationName(org);
        b.setBuyerType(BuyerType.WHOLESALE);
        b.setRegisteredLocation("Nashik");
        b.setDeliveryLocation("Nashik");
        b.setVerificationStatus(VerificationStatus.VERIFIED);
        return buyerRepository.save(b);
    }

    private Order createOrder(Buyer buyer, SupplyListing supply, Product product, OrderStatus status) {
        Order o = new Order();
        o.setOrderNumber("KN-10B-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase());
        o.setBuyer(buyer);
        o.setSubtotal(new BigDecimal("1600.00"));
        o.setLogisticsFee(BigDecimal.ZERO);
        o.setTotalAmount(new BigDecimal("1600.00"));
        o.setCurrency("INR");
        o.setDeliveryAddressSnapshot("APMC Gate 1");
        o.setStatus(status);
        o.setPlacedAt(Instant.now());
        o = orderRepository.save(o);

        OrderItem item = new OrderItem();
        item.setOrder(o);
        item.setSupplyListing(supply);
        item.setProduct(product);
        item.setProductNameSnapshot(product.getName());
        item.setQualityGradeSnapshot(QualityGrade.A);
        item.setQuantity(new BigDecimal("40.000"));
        item.setUnit(QuantityUnit.KG);
        item.setUnitPrice(new BigDecimal("40.00"));
        item.setLineTotal(new BigDecimal("1600.00"));
        orderItemRepository.save(item);
        o.getItems().add(item);
        return orderRepository.save(o);
    }

    private String token(User u, RoleAccount ra) {
        return jwtService.generateAccessToken(
                u.getId(), ra.getId(), ra.getRole().name(), u.getTokenVersion(),
                authorityResolver.resolveAuthorities(ra.getRole().name()));
    }

    private record TestBundle(
            Farmer farmerA, Buyer buyer, Order confirmedOrder, Order deliveredOrder, Payment payment,
            String farmerAToken, String farmerBToken, String buyerToken
    ) {}
}
