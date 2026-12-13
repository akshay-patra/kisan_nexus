package com.kisannexus.finance;

import com.kisannexus.buyers.Buyer;
import com.kisannexus.buyers.BuyerRepository;
import com.kisannexus.common.enums.*;
import com.kisannexus.farmers.Farmer;
import com.kisannexus.farmers.FarmerRepository;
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
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "app.payment.provider=RAZORPAY_TEST",
        "app.payment.api-key=test_key_123",
        "app.payment.webhook-secret=test_webhook_secret_456"
})
@ActiveProfiles("test")
@Transactional
class FarmerStage8FinanceIntegrationTest {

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
    @Autowired private FinancialTransactionRepository transactionRepository;
    @Autowired private JwtService jwtService;
    @Autowired private AuthorityResolver authorityResolver;
    @Autowired private ObjectMapper objectMapper;

    private MockMvc mockMvc;

    @BeforeEach
    void setup() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Test
    void fullPaymentWebhookSettlementRefundDisputePayoutAndSecurityWorkflow() throws Exception {
        User farmerUser = createUser("Stage8 Farmer", "+919800001111", "s8farmer@example.com");
        RoleAccount farmerRa = createRoleAccount(farmerUser, UserRole.FARMER);
        Farmer farmer = new Farmer();
        farmer.setRoleAccount(farmerRa);
        farmer.setFarmLocation("Nashik, MH");
        farmer.setVerificationStatus(VerificationStatus.VERIFIED);
        farmer = farmerRepository.save(farmer);

        User otherFarmerUser = createUser("Other Farmer", "+919800001122", "s8other@example.com");
        RoleAccount otherRa = createRoleAccount(otherFarmerUser, UserRole.FARMER);
        Farmer otherFarmer = new Farmer();
        otherFarmer.setRoleAccount(otherRa);
        otherFarmer.setFarmLocation("Pune, MH");
        otherFarmer.setVerificationStatus(VerificationStatus.VERIFIED);
        farmerRepository.save(otherFarmer);

        User buyerUser = createUser("Stage8 Buyer", "+919800002222", "s8buyer@example.com");
        RoleAccount buyerRa = createRoleAccount(buyerUser, UserRole.BUYER);
        Buyer buyer = new Buyer();
        buyer.setRoleAccount(buyerRa);
        buyer.setName("S8 Agro Buyer");
        buyer.setOrganizationName("S8 Agro Wholesale");
        buyer.setBuyerType(BuyerType.WHOLESALE);
        buyer.setRegisteredLocation("Nashik");
        buyer.setDeliveryLocation("Nashik");
        buyer.setVerificationStatus(VerificationStatus.VERIFIED);
        buyer = buyerRepository.save(buyer);

        User adminUser = createUser("Stage8 Admin", "+919800003333", "s8admin@example.com");
        RoleAccount adminRa = createRoleAccount(adminUser, UserRole.ADMIN);

        String farmerToken = jwtService.generateAccessToken(
                farmerUser.getId(), farmerRa.getId(), UserRole.FARMER.name(), farmerUser.getTokenVersion(),
                authorityResolver.resolveAuthorities(UserRole.FARMER.name()));
        String otherFarmerToken = jwtService.generateAccessToken(
                otherFarmerUser.getId(), otherRa.getId(), UserRole.FARMER.name(), otherFarmerUser.getTokenVersion(),
                authorityResolver.resolveAuthorities(UserRole.FARMER.name()));
        String buyerToken = jwtService.generateAccessToken(
                buyerUser.getId(), buyerRa.getId(), UserRole.BUYER.name(), buyerUser.getTokenVersion(),
                authorityResolver.resolveAuthorities(UserRole.BUYER.name()));
        String adminToken = jwtService.generateAccessToken(
                adminUser.getId(), adminRa.getId(), UserRole.ADMIN.name(), adminUser.getTokenVersion(),
                authorityResolver.resolveAuthorities(UserRole.ADMIN.name()));

        Product prod = productRepository.findAll().stream().findFirst().orElseGet(() -> {
            Product p = new Product();
            p.setName("Onion S8");
            p.setCategory("Vegetables");
            p.setBaseUnit(QuantityUnit.QUINTAL);
            p.setActive(true);
            return productRepository.save(p);
        });

        SupplyListing supply = new SupplyListing();
        supply.setFarmer(farmer);
        supply.setProduct(prod);
        supply.setQuantityAvailable(new BigDecimal("50"));
        supply.setUnit(QuantityUnit.QUINTAL);
        supply.setExpectedPricePerUnit(new BigDecimal("2000"));
        supply.setQuality(QualityGrade.A);
        supply.setLocation("Nashik");
        supply.setAvailableFrom(LocalDate.now());
        supply.setStatus(SupplyStatus.AVAILABLE);
        supply = supplyRepository.save(supply);

        Order order = new Order();
        order.setOrderNumber("KN-S8-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase());
        order.setBuyer(buyer);
        order.setSubtotal(new BigDecimal("20000.00"));
        order.setLogisticsFee(BigDecimal.ZERO);
        order.setTotalAmount(new BigDecimal("20000.00"));
        order.setCurrency("INR");
        order.setDeliveryAddressSnapshot("Nashik Mandi");
        order.setStatus(OrderStatus.DELIVERED);
        order.setPlacedAt(Instant.now());
        order = orderRepository.save(order);

        OrderItem item = new OrderItem();
        item.setOrder(order);
        item.setSupplyListing(supply);
        item.setProduct(prod);
        item.setProductNameSnapshot(prod.getName());
        item.setQualityGradeSnapshot(QualityGrade.A);
        item.setQuantity(new BigDecimal("10"));
        item.setUnit(QuantityUnit.QUINTAL);
        item.setUnitPrice(new BigDecimal("2000.00"));
        item.setLineTotal(new BigDecimal("20000.00"));
        orderItemRepository.save(item);
        order.getItems().add(item);

        // 1. Payout account masking
        mockMvc.perform(post("/api/farmer/finance/payout-accounts")
                        .header("Authorization", "Bearer " + farmerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"accountHolderName":"Stage8 Farmer","bankName":"SBI","ifscCode":"SBIN0001234","accountNumber":"123456789012","upiId":"farmer@okaxis"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.accountNumberMasked").value("XXXXXXXX9012"))
                .andExpect(jsonPath("$.accountNumberLast4").value("9012"));

        // 2. Buyer cannot access farmer payout accounts
        mockMvc.perform(get("/api/farmer/finance/payout-accounts")
                        .header("Authorization", "Bearer " + buyerToken))
                .andExpect(status().isForbidden());

        // 3. Fake gateway credentials do not enable payment collection.
        String initBody = """
                {"orderId":%d,"paymentMethod":"UPI","idempotencyKey":"idem-pay-s8-1"}
                """.formatted(order.getId());
        mockMvc.perform(post("/api/buyer/finance/payments/initiate")
                        .header("Authorization", "Bearer " + buyerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(initBody))
                .andExpect(status().isServiceUnavailable());
        mockMvc.perform(get("/api/buyer/finance/payments")
                        .header("Authorization", "Bearer " + buyerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());

        Payment payment = new Payment();
        payment.setPaymentReference("PAY-S8-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        payment.setOrder(order);
        payment.setBuyer(buyer);
        payment.setFarmer(farmer);
        payment.setGrossOrderAmount(new BigDecimal("20000.00"));
        payment.setPaymentAmount(new BigDecimal("20000.00"));
        payment.setCurrency("INR");
        payment.setGatewayProvider("TEST_FIXTURE");
        payment.setStatus(PaymentStatus.SUCCESSFUL);
        payment.setVerifiedAt(Instant.now());
        payment = paymentRepository.save(payment);
        String payRef = payment.getPaymentReference();
        Long paymentId = payment.getId();

        FinancialTransaction transaction = new FinancialTransaction();
        transaction.setTransactionReference("TX-S8-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        transaction.setOrder(order);
        transaction.setPayment(payment);
        transaction.setFarmer(farmer);
        transaction.setBuyer(buyer);
        transaction.setCategory(FinancialTransactionCategory.BUYER_PAYMENT);
        transaction.setDirection(EntryDirection.CREDIT);
        transaction.setAmount(new BigDecimal("20000.00"));
        transaction.setCurrency("INR");
        transaction.setDescription("Verified payment fixture");
        transactionRepository.save(transaction);

        // 4. Generic HMAC credentials do not enable provider-specific webhook verification.
        String webhookPayload = """
                {"provider":"RAZORPAY_TEST","eventId":"evt-s8-1","eventType":"payment.captured","paymentReference":"%s","gatewayPaymentRef":"gw_123","status":"SUCCESSFUL"}
                """.formatted(payRef);
        mockMvc.perform(post("/api/webhooks/payments")
                        .header("X-Payment-Signature", "invalid-sig")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(webhookPayload))
                .andExpect(status().isServiceUnavailable());

        // 6. Farmer earnings are derived from the verified payment record.
        mockMvc.perform(get("/api/farmer/finance/earnings")
                        .header("Authorization", "Bearer " + farmerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paymentsReceived").value(20000.00));

        mockMvc.perform(get("/api/buyer/finance/transactions")
                        .header("Authorization", "Bearer " + buyerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].counterpartyName").value("Stage8 Farmer"))
                .andExpect(jsonPath("$.totalElements").value(1));

        mockMvc.perform(get("/api/buyer/finance/transactions")
                        .header("Authorization", "Bearer " + farmerToken))
                .andExpect(status().isForbidden());

        // 7. Admin updates fee config to 2% fee, 0% tax
        mockMvc.perform(put("/api/admin/finance/fee-config")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"platformFeePercent":2.00,"taxPercent":0.00,"settlementHoldDays":0,"notes":"QA fee"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.platformFeePercent").value(2.00));

        // 8. Farmer requests settlement -> 20000 - 400 fee = 19600 net
        MvcResult stlRes = mockMvc.perform(post("/api/farmer/finance/settlements")
                        .header("Authorization", "Bearer " + farmerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"orderId":%d,"periodLabel":"Dec 2026","idempotencyKey":"idem-stl-s8-1"}
                                """.formatted(order.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.platformFeeAmount").value(400.00))
                .andExpect(jsonPath("$.netPayableAmount").value(19600.00))
                .andReturn();
        Long settlementId = objectMapper.readTree(stlRes.getResponse().getContentAsString()).get("id").asLong();

        // Other farmer cannot request settlement on this order (403)
        mockMvc.perform(post("/api/farmer/finance/settlements")
                        .header("Authorization", "Bearer " + otherFarmerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"orderId":%d,"periodLabel":"Dec 2026"}
                                """.formatted(order.getId())))
                .andExpect(status().isForbidden());

        // A settlement cannot be marked paid without a verified payout integration.
        mockMvc.perform(patch("/api/admin/finance/settlements/" + settlementId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"COMPLETED","payoutReference":"UTR-S8-999"}
                                """))
                .andExpect(status().isServiceUnavailable());

        // 9. Partial refund & over-limit rejection
        MvcResult refRes = mockMvc.perform(post("/api/buyer/finance/refunds")
                        .header("Authorization", "Bearer " + buyerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"paymentId":%d,"refundAmount":2000.00,"reason":"Weight shortage"}
                                """.formatted(paymentId)))
                .andExpect(status().isCreated())
                .andReturn();
        Long refundId = objectMapper.readTree(refRes.getResponse().getContentAsString()).get("id").asLong();

        // Over-limit refund rejected (400)
        mockMvc.perform(post("/api/buyer/finance/refunds")
                        .header("Authorization", "Bearer " + buyerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"paymentId":%d,"refundAmount":25000.00,"reason":"Too large"}
                                """.formatted(paymentId)))
                .andExpect(status().isBadRequest());

        // Farmer cannot approve refund (403)
        mockMvc.perform(patch("/api/admin/finance/refunds/" + refundId)
                        .header("Authorization", "Bearer " + farmerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"COMPLETED","resolutionNote":"Self approve"}
                                """))
                .andExpect(status().isForbidden());

        // A refund cannot be marked complete without verified provider processing.
        mockMvc.perform(patch("/api/admin/finance/refunds/" + refundId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"COMPLETED","providerRefundRef":"rfnd_s8_1","resolutionNote":"Approved shortage"}
                                """))
                .andExpect(status().isServiceUnavailable());

        mockMvc.perform(get("/api/buyer/finance/refunds")
                        .header("Authorization", "Bearer " + buyerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("REQUESTED"));

        // 10. CSV Export works and returns header + rows
        MvcResult csvRes = mockMvc.perform(get("/api/farmer/finance/transactions/export")
                        .header("Authorization", "Bearer " + farmerToken))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(csvRes.getResponse().getContentAsString()).contains("TransactionRef,OrderNumber,Category");
    }

    private User createUser(String name, String mobile, String email) {
        User u = new User();
        u.setFullName(name);
        u.setMobileNumber(mobile);
        u.setEmail(email);
        u.setEmailVerified(true);
        u.setMobileVerified(true);
        u.setPasswordHash("{noop}Pass@123456");
        u.setIdentityStatus(IdentityStatus.ACTIVE);
        return userRepository.save(u);
    }

    private RoleAccount createRoleAccount(User u, UserRole role) {
        RoleAccount ra = new RoleAccount();
        ra.setUser(u);
        ra.setRole(role);
        ra.setRoleStatus(RoleStatus.ACTIVE);
        ra.setEmail(u.getEmail());
        ra.setEmailVerified(true);
        ra.setProfileCompleted(true);
        return roleAccountRepository.save(ra);
    }

}
