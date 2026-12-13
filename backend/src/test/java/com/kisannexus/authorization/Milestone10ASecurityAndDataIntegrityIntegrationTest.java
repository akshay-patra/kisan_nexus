package com.kisannexus.authorization;

import com.kisannexus.authentication.RefreshToken;
import com.kisannexus.authentication.RefreshTokenRepository;
import com.kisannexus.buyers.Buyer;
import com.kisannexus.buyers.BuyerRepository;
import com.kisannexus.common.enums.*;
import com.kisannexus.communication.ConversationRepository;
import com.kisannexus.communication.SupportTicketRepository;
import com.kisannexus.farmers.Farmer;
import com.kisannexus.farmers.FarmerRepository;
import com.kisannexus.finance.FinancialDisputeRepository;
import com.kisannexus.finance.Payment;
import com.kisannexus.finance.PaymentRepository;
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
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
class Milestone10ASecurityAndDataIntegrityIntegrationTest {

    private static final String TRUSTED_ORIGIN = "http://localhost:3000";
    private static final AtomicLong SEQ = new AtomicLong(9550000000L);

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
    @Autowired private FinancialDisputeRepository disputeRepository;
    @Autowired private ConversationRepository conversationRepository;
    @Autowired private SupportTicketRepository supportTicketRepository;
    @Autowired private RefreshTokenRepository refreshTokenRepository;
    @Autowired private JwtService jwtService;
    @Autowired private AuthorityResolver authorityResolver;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private TransactionTemplate transactionTemplate;

    private MockMvc mockMvc;

    @BeforeEach
    void setup() {
        this.mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @Test
    void task10A1_conversationOwnershipAndMessagingPermissionsAreEnforced() throws Exception {
        ActorBundle bundle = transactionTemplate.execute(status -> createMarketplaceBundle("10A1"));
        assertNotNull(bundle);

        // 1. Cross-farmer supply ID rejected -> 403
        mockMvc.perform(post("/api/farmer/stage9/conversations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bundle.farmerAToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"counterpartyId":%d,"supplyListingId":%d,"subject":"Foreign supply test"}
                                """.formatted(bundle.buyer().getId(), bundle.supplyB().getId())))
                .andExpect(status().isForbidden());

        // 2. Cross-farmer order ID rejected -> 403
        mockMvc.perform(post("/api/farmer/stage9/conversations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bundle.farmerAToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"counterpartyId":%d,"orderId":%d,"subject":"Foreign order test"}
                                """.formatted(bundle.buyer().getId(), bundle.orderB().getId())))
                .andExpect(status().isForbidden());

        // 3. Supply belonging to Farmer A but NOT belonging to Order A rejected -> 400
        mockMvc.perform(post("/api/farmer/stage9/conversations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bundle.farmerAToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"counterpartyId":%d,"supplyListingId":%d,"orderId":%d,"subject":"Mismatched order supply"}
                                """.formatted(bundle.buyer().getId(), bundle.supplyAExtra().getId(), bundle.orderA().getId())))
                .andExpect(status().isBadRequest());

        // 4. Nonexistent orderId rejected -> 400
        mockMvc.perform(post("/api/farmer/stage9/conversations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bundle.farmerAToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"counterpartyId":%d,"orderId":99999999,"subject":"Missing order"}
                                """.formatted(bundle.buyer().getId())))
                .andExpect(status().isBadRequest());

        assertTrue(conversationRepository.findByFarmerIdAndBuyerId(bundle.farmerA().getId(), bundle.buyer().getId()).isEmpty());

        // 5. Valid Farmer A conversation with owned supply + matching order -> 201
        MvcResult okRes = mockMvc.perform(post("/api/farmer/stage9/conversations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bundle.farmerAToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"counterpartyId":%d,"supplyListingId":%d,"orderId":%d,"subject":"Order A chat"}
                                """.formatted(bundle.buyer().getId(), bundle.supplyA().getId(), bundle.orderA().getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.supplyListingId").value(bundle.supplyA().getId()))
                .andExpect(jsonPath("$.orderId").value(bundle.orderA().getId()))
                .andReturn();
        long convId = objectMapper.readTree(okRes.getResponse().getContentAsString()).get("id").asLong();

        // 6. Buyer participates in existing permitted conversation -> 201 lookup / message
        mockMvc.perform(post("/api/buyer/stage9/conversations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bundle.buyerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"counterpartyId":%d,"orderId":%d}
                                """.formatted(bundle.farmerA().getId(), bundle.orderA().getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(convId));

        // 7. Existing conversation lookup still rejects unauthorized supply attachment -> 403
        mockMvc.perform(post("/api/farmer/stage9/conversations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bundle.farmerAToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"counterpartyId":%d,"supplyListingId":%d}
                                """.formatted(bundle.buyer().getId(), bundle.supplyB().getId())))
                .andExpect(status().isForbidden());

        // 8. Disabling allowBuyerMessages blocks existing conversation lookup & message send by Buyer -> 403
        mockMvc.perform(put("/api/farmer/stage9/preferences")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bundle.farmerAToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"preferredLanguage":"en","dateFormat":"DD/MM/YYYY","numberFormat":"en-IN","currencyDisplay":"INR","timezone":"Asia/Kolkata","profilePublic":true,"allowBuyerMessages":false,"highContrast":false}
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/buyer/stage9/conversations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bundle.buyerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"counterpartyId":%d}
                                """.formatted(bundle.farmerA().getId())))
                .andExpect(status().isForbidden());

        // 9. Unauthorized role (ADMIN) and unauthenticated requests blocked
        mockMvc.perform(post("/api/farmer/stage9/conversations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bundle.adminToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"counterpartyId":%d}
                                """.formatted(bundle.buyer().getId())))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/farmer/stage9/conversations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"counterpartyId":%d}
                                """.formatted(bundle.buyer().getId())))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void task10A2_disputeOwnershipPaymentLinkageStatesAndDuplicateProtection() throws Exception {
        ActorBundle bundle = transactionTemplate.execute(status -> createMarketplaceBundle("10A2"));
        assertNotNull(bundle);

        long disputesBefore = disputeRepository.count();

        // 1. Farmer A using Farmer B's payment ID -> 403
        mockMvc.perform(post("/api/farmer/finance/disputes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bundle.farmerAToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"orderId":%d,"paymentId":%d,"subject":"IDOR payment","description":"Foreign payment"}
                                """.formatted(bundle.orderA().getId(), bundle.paymentB().getId())))
                .andExpect(status().isForbidden());

        // 2. Farmer A using Farmer B's order ID -> 403
        mockMvc.perform(post("/api/farmer/finance/disputes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bundle.farmerAToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"orderId":%d,"paymentId":%d,"subject":"IDOR order","description":"Foreign order"}
                                """.formatted(bundle.orderB().getId(), bundle.paymentB().getId())))
                .andExpect(status().isForbidden());

        // 3. Farmer A's payment from Order A2 linked to Order A -> 400
        mockMvc.perform(post("/api/farmer/finance/disputes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bundle.farmerAToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"orderId":%d,"paymentId":%d,"subject":"Mismatched payment","description":"Different order payment"}
                                """.formatted(bundle.orderA().getId(), bundle.paymentA2().getId())))
                .andExpect(status().isBadRequest());

        // 4. Nonexistent payment ID -> 400
        mockMvc.perform(post("/api/farmer/finance/disputes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bundle.farmerAToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"orderId":%d,"paymentId":99999999,"subject":"Missing payment","description":"Does not exist"}
                                """.formatted(bundle.orderA().getId())))
                .andExpect(status().isBadRequest());

        // 5. Invalid order state (PENDING) -> 409
        mockMvc.perform(post("/api/farmer/finance/disputes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bundle.farmerAToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"orderId":%d,"subject":"Pending order","description":"Too early"}
                                """.formatted(bundle.pendingOrderA().getId())))
                .andExpect(status().isConflict());

        // 6. Invalid payment state (CREATED) -> 409
        mockMvc.perform(post("/api/farmer/finance/disputes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bundle.farmerAToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"orderId":%d,"paymentId":%d,"subject":"Created payment","description":"Not processed"}
                                """.formatted(bundle.orderA2().getId(), bundle.createdPaymentA2().getId())))
                .andExpect(status().isConflict());

        // Ensure zero partial DB changes occurred across all failed validations
        assertEquals(disputesBefore, disputeRepository.count());

        // 7. Wrong role & unauthenticated rejected
        mockMvc.perform(post("/api/farmer/finance/disputes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bundle.adminToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"orderId":%d,"paymentId":%d,"subject":"Admin wrong role","description":"Not allowed"}
                                """.formatted(bundle.orderA().getId(), bundle.paymentA().getId())))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/farmer/finance/disputes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"orderId":%d,"paymentId":%d,"subject":"Unauth","description":"No token"}
                                """.formatted(bundle.orderA().getId(), bundle.paymentA().getId())))
                .andExpect(status().isUnauthorized());

        // 8. Valid dispute creation by owning Farmer A -> 201
        mockMvc.perform(post("/api/farmer/finance/disputes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bundle.farmerAToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"orderId":%d,"paymentId":%d,"subject":"Short settlement","description":"Valid farmer dispute","disputedAmount":500.00}
                                """.formatted(bundle.orderA().getId(), bundle.paymentA().getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.orderId").value(bundle.orderA().getId()))
                .andExpect(jsonPath("$.paymentId").value(bundle.paymentA().getId()))
                .andExpect(jsonPath("$.status").value("OPEN"));

        // 9. Duplicate active dispute for same order/payment rejected -> 409
        mockMvc.perform(post("/api/farmer/finance/disputes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bundle.farmerAToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"orderId":%d,"paymentId":%d,"subject":"Duplicate dispute","description":"Should fail"}
                                """.formatted(bundle.orderA().getId(), bundle.paymentA().getId())))
                .andExpect(status().isConflict());

        assertEquals(disputesBefore + 1, disputeRepository.count());
    }

    @Test
    void task10A3_supportTicketOrderOwnershipValidation() throws Exception {
        ActorBundle bundle = transactionTemplate.execute(status -> createMarketplaceBundle("10A3"));
        assertNotNull(bundle);

        long countBefore = supportTicketRepository.count();

        // 1. Valid ticket without an order -> 201
        mockMvc.perform(post("/api/farmer/stage9/tickets")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bundle.farmerAToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"category":"ACCOUNT","subject":"General question","description":"Ticket without relatedOrderId"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.relatedOrderId").isEmpty());

        // 2. Valid ticket linked to Farmer A's own order -> 201
        mockMvc.perform(post("/api/farmer/stage9/tickets")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bundle.farmerAToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"category":"ORDER","relatedOrderId":%d,"subject":"My order help","description":"Valid own order ticket"}
                                """.formatted(bundle.orderA().getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.relatedOrderId").value(bundle.orderA().getId()));

        // 3. Farmer A linking Farmer B's order -> 403
        mockMvc.perform(post("/api/farmer/stage9/tickets")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bundle.farmerAToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"category":"ORDER","relatedOrderId":%d,"subject":"Foreign order","description":"Should reject"}
                                """.formatted(bundle.orderB().getId())))
                .andExpect(status().isForbidden());

        // 4. Buyer B linking an unrelated order -> 403
        mockMvc.perform(post("/api/buyer/stage9/tickets")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bundle.otherBuyerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"category":"ORDER","relatedOrderId":%d,"subject":"Unrelated buyer order","description":"Should reject"}
                                """.formatted(bundle.orderA().getId())))
                .andExpect(status().isForbidden());

        // 5. Nonexistent relatedOrderId -> 400
        mockMvc.perform(post("/api/farmer/stage9/tickets")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bundle.farmerAToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"category":"ORDER","relatedOrderId":99999999,"subject":"Missing order","description":"Should reject"}
                                """))
                .andExpect(status().isBadRequest());

        // 6. Unauthenticated -> 401
        mockMvc.perform(post("/api/farmer/stage9/tickets")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"category":"GENERAL","subject":"No auth","description":"Should reject"}
                                """))
                .andExpect(status().isUnauthorized());

        assertEquals(countBefore + 2, supportTicketRepository.count());
    }

    @Test
    void task10A4_supplyVerificationLifecyclePreventsDirectPublishAndPreservesAdminApproval() throws Exception {
        ActorBundle bundle = transactionTemplate.execute(status -> createMarketplaceBundle("10A4"));
        assertNotNull(bundle);

        // 1. Farmer creates DRAFT listing
        MvcResult createRes = mockMvc.perform(post("/api/farmer/supply-portal")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bundle.farmerAToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "productId": %d,
                                  "quantityAvailable": 100.000,
                                  "unit": "KG",
                                  "expectedPricePerUnit": 32.00,
                                  "quality": "A",
                                  "availableFrom": "%s",
                                  "availableUntil": "%s",
                                  "saveAsDraft": true
                                }
                                """.formatted(bundle.product().getId(), LocalDate.now(), LocalDate.now().plusDays(10))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andReturn();
        long listingId = objectMapper.readTree(createRes.getResponse().getContentAsString()).get("id").asLong();

        // 2. Farmer attempting direct DRAFT -> AVAILABLE is rejected (400)
        mockMvc.perform(patch("/api/farmer/supply-portal/" + listingId + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bundle.farmerAToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetStatus\":\"AVAILABLE\",\"reason\":\"Bypass verification\"}"))
                .andExpect(status().isBadRequest());

        // 3. Farmer cannot bypass via DRAFT -> PENDING_VERIFICATION -> PAUSED -> AVAILABLE either (409)
        mockMvc.perform(patch("/api/farmer/supply-portal/" + listingId + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bundle.farmerAToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetStatus\":\"PENDING_VERIFICATION\",\"reason\":\"Submit for verification\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING_VERIFICATION"));

        mockMvc.perform(patch("/api/farmer/supply-portal/" + listingId + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bundle.farmerAToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetStatus\":\"PAUSED\",\"reason\":\"Pause before approval\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAUSED"));

        mockMvc.perform(patch("/api/farmer/supply-portal/" + listingId + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bundle.farmerAToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetStatus\":\"AVAILABLE\",\"reason\":\"Unverified resume\"}"))
                .andExpect(status().isConflict());

        // Return to PENDING_VERIFICATION and attach evidence via capture session
        mockMvc.perform(patch("/api/farmer/supply-portal/" + listingId + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bundle.farmerAToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetStatus\":\"PENDING_VERIFICATION\",\"reason\":\"Resubmit\"}"))
                .andExpect(status().isOk());

        MvcResult sessRes = mockMvc.perform(post("/api/farmer/supply-portal/capture-sessions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bundle.farmerAToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"supplyListingId\":" + listingId + "}"))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode sessJson = objectMapper.readTree(sessRes.getResponse().getContentAsString());
        String sessionToken = sessJson.get("sessionToken").asString();
        String challengeNonce = sessJson.get("challengeNonce").asString();

        byte[] jpegBytes = new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0x00, 0x10, 0x4A, 0x46};
        MockMultipartFile jpg = new MockMultipartFile("files", "verified.jpg", "image/jpeg", jpegBytes);
        mockMvc.perform(multipart("/api/farmer/supply-portal/" + listingId + "/evidence")
                        .file(jpg)
                        .param("sessionToken", sessionToken)
                        .param("challengeNonce", challengeNonce)
                        .param("evidenceSource", "CAMERA_CAPTURE")
                        .param("latitude", "19.0760")
                        .param("longitude", "72.8777")
                        .param("accuracyMeters", "12")
                        .param("locationSource", "BROWSER_GPS")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bundle.farmerAToken()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.supply.status").value("PENDING_VERIFICATION"));

        // 4. Unauthorized farmer cannot call Admin approval -> 403
        mockMvc.perform(patch("/api/admin/supply/" + listingId + "/verify")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bundle.farmerAToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"verificationStatus\":\"EVIDENCE_ACCEPTED\"}"))
                .andExpect(status().isForbidden());

        // 5. Admin performs approval -> AVAILABLE
        mockMvc.perform(patch("/api/admin/supply/" + listingId + "/verify")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bundle.adminToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"verificationStatus":"EVIDENCE_ACCEPTED","inspectionStatus":"PASSED","gradeObserved":"A","remarks":"Verified"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("AVAILABLE"))
                .andExpect(jsonPath("$.verificationStatus").value("EVIDENCE_ACCEPTED"));

        // 6. Verified listing can PAUSE and resume back to AVAILABLE
        mockMvc.perform(patch("/api/farmer/supply-portal/" + listingId + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bundle.farmerAToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetStatus\":\"PAUSED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAUSED"));

        mockMvc.perform(patch("/api/farmer/supply-portal/" + listingId + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bundle.farmerAToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetStatus\":\"AVAILABLE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("AVAILABLE"));

        // 7. Material update invalidates EVIDENCE_ACCEPTED -> UNDER_REVIEW; pausing afterwards prevents unverified resume -> 409
        mockMvc.perform(put("/api/farmer/supply-portal/" + listingId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bundle.farmerAToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"expectedPricePerUnit\": 45.00}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verificationStatus").value("UNDER_REVIEW"));

        mockMvc.perform(patch("/api/farmer/supply-portal/" + listingId + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bundle.farmerAToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetStatus\":\"PAUSED\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(patch("/api/farmer/supply-portal/" + listingId + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bundle.farmerAToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetStatus\":\"AVAILABLE\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void task10A5_passwordChangeRevokesActiveRefreshTokensAndPreservesAuthWorkflow() throws Exception {
        User farmerUser = transactionTemplate.execute(status -> {
            long n = SEQ.incrementAndGet();
            User u = new User();
            u.setFullName("Password Revoke Farmer");
            u.setMobileNumber("+91" + n);
            u.setEmail("pwdrevoke." + n + "@example.com");
            u.setEmailVerified(true);
            u.setMobileVerified(true);
            u.setPasswordHash(passwordEncoder.encode("InitialPass#2026"));
            u.setIdentityStatus(IdentityStatus.ACTIVE);
            u = userRepository.saveAndFlush(u);

            RoleAccount ra = new RoleAccount();
            ra.setUser(u);
            ra.setRole(UserRole.FARMER);
            ra.setRoleStatus(RoleStatus.ACTIVE);
            ra.setEmail(u.getEmail());
            ra.setEmailVerified(true);
            ra.setProfileCompleted(true);
            roleAccountRepository.saveAndFlush(ra);
            return u;
        });
        assertNotNull(farmerUser);

        // 1. Login with initial password -> receives access token + HttpOnly refresh cookie
        MvcResult loginRes = mockMvc.perform(post("/api/auth/login")
                        .header("Origin", TRUSTED_ORIGIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"identifier":"%s","password":"InitialPass#2026"}
                                """.formatted(farmerUser.getEmail())))
                .andExpect(status().isOk())
                // Commented by agent, reason: LoginResponse exposes accessToken and selectedRole rather than an authenticated boolean field
                // .andExpect(jsonPath("$.authenticated").value(true))
                // End commented by agent
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.selectedRole.role").value("FARMER"))
                .andReturn();
        String oldAccessToken = objectMapper.readTree(loginRes.getResponse().getContentAsString()).get("accessToken").asString();
        String oldRefreshToken = extractRefreshCookie(loginRes);

        // Verify refresh works prior to password change (rotation)
        // Commented by agent, reason: Include required X-Requested-With header for CSRF-protected refresh/logout endpoints
        // MvcResult refreshBefore = mockMvc.perform(post("/api/auth/refresh")
        //         .header("Origin", TRUSTED_ORIGIN)
        //         .cookie(new Cookie("KISAN_REFRESH_TOKEN", oldRefreshToken)))
        // End commented by agent
        MvcResult refreshBefore = mockMvc.perform(post("/api/auth/refresh")
                        .header("Origin", TRUSTED_ORIGIN)
                        .header("X-Requested-With", "XMLHttpRequest")
                        .cookie(new Cookie("KISAN_REFRESH_TOKEN", oldRefreshToken)))
                .andExpect(status().isOk())
                .andReturn();
        String rotatedRefreshToken = extractRefreshCookie(refreshBefore);
        String rotatedAccessToken = objectMapper.readTree(refreshBefore.getResponse().getContentAsString()).get("accessToken").asString();

        // 2. Change password via Stage 9 endpoint
        mockMvc.perform(post("/api/farmer/stage9/security/change-password")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + rotatedAccessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"currentPassword":"InitialPass#2026","newPassword":"UpdatedPass#2026"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.changed").value(true));

        // 3. Old and rotated access tokens are rejected immediately (tokenVersion incremented)
        mockMvc.perform(get("/api/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + oldAccessToken))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + rotatedAccessToken))
                .andExpect(status().isUnauthorized());

        // 4. All active refresh tokens for user were revoked with PASSWORD_RESET reason
        List<RefreshToken> activeAfter = refreshTokenRepository.findByUserIdAndRevokedAtIsNull(farmerUser.getId());
        assertTrue(activeAfter.isEmpty(), "Expected all active refresh tokens to be revoked after password change");

        mockMvc.perform(post("/api/auth/refresh")
                        .header("Origin", TRUSTED_ORIGIN)
                        .header("X-Requested-With", "XMLHttpRequest")
                        .cookie(new Cookie("KISAN_REFRESH_TOKEN", oldRefreshToken)))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/auth/refresh")
                        .header("Origin", TRUSTED_ORIGIN)
                        .header("X-Requested-With", "XMLHttpRequest")
                        .cookie(new Cookie("KISAN_REFRESH_TOKEN", rotatedRefreshToken)))
                .andExpect(status().isUnauthorized());

        // 5. Old password rejected, new password succeeds and supports refresh & logout regression
        mockMvc.perform(post("/api/auth/login")
                        .header("Origin", TRUSTED_ORIGIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"identifier":"%s","password":"InitialPass#2026"}
                                """.formatted(farmerUser.getEmail())))
                .andExpect(status().isUnauthorized());

        MvcResult newLogin = mockMvc.perform(post("/api/auth/login")
                        .header("Origin", TRUSTED_ORIGIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"identifier":"%s","password":"UpdatedPass#2026"}
                                """.formatted(farmerUser.getEmail())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.selectedRole.role").value("FARMER"))
                .andReturn();
        String newRefreshToken = extractRefreshCookie(newLogin);

        mockMvc.perform(post("/api/auth/logout")
                        .header("Origin", TRUSTED_ORIGIN)
                        .header("X-Requested-With", "XMLHttpRequest")
                        .cookie(new Cookie("KISAN_REFRESH_TOKEN", newRefreshToken)))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/auth/refresh")
                        .header("Origin", TRUSTED_ORIGIN)
                        .header("X-Requested-With", "XMLHttpRequest")
                        .cookie(new Cookie("KISAN_REFRESH_TOKEN", newRefreshToken)))
                .andExpect(status().isUnauthorized());
    }

    private String extractRefreshCookie(MvcResult result) {
        String setCookie = result.getResponse().getHeader(HttpHeaders.SET_COOKIE);
        assertNotNull(setCookie, "Expected Set-Cookie header");
        String prefix = "KISAN_REFRESH_TOKEN=";
        int start = setCookie.indexOf(prefix);
        assertTrue(start >= 0, "Expected KISAN_REFRESH_TOKEN cookie");
        int valueStart = start + prefix.length();
        int valueEnd = setCookie.indexOf(';', valueStart);
        return valueEnd > valueStart ? setCookie.substring(valueStart, valueEnd) : setCookie.substring(valueStart);
    }

    private ActorBundle createMarketplaceBundle(String prefix) {
        Product product = new Product();
        product.setName(prefix + "-Onion-" + System.nanoTime());
        product.setCategory("Vegetables");
        product.setBaseUnit(QuantityUnit.KG);
        product.setActive(true);
        product = productRepository.save(product);

        User uFA = createUser(prefix + " Farmer A");
        RoleAccount raFA = createRole(uFA, UserRole.FARMER);
        Farmer fA = createFarmer(raFA, "Nashik");

        User uFB = createUser(prefix + " Farmer B");
        RoleAccount raFB = createRole(uFB, UserRole.FARMER);
        Farmer fB = createFarmer(raFB, "Pune");

        User uBA = createUser(prefix + " Buyer A");
        RoleAccount raBA = createRole(uBA, UserRole.BUYER);
        Buyer bA = createBuyer(raBA, prefix + " Agro Buyer");

        User uBB = createUser(prefix + " Buyer B");
        RoleAccount raBB = createRole(uBB, UserRole.BUYER);
        createBuyer(raBB, prefix + " Other Buyer");

        User uAdmin = createUser(prefix + " Admin");
        RoleAccount raAdmin = createRole(uAdmin, UserRole.ADMIN);

        SupplyListing supplyA = createVerifiedSupply(fA, product);
        SupplyListing supplyAExtra = createVerifiedSupply(fA, product);
        SupplyListing supplyB = createVerifiedSupply(fB, product);

        Order orderA = createOrder(bA, supplyA, product, OrderStatus.DELIVERED);
        Order orderA2 = createOrder(bA, supplyAExtra, product, OrderStatus.CONFIRMED);
        Order pendingOrderA = createOrder(bA, supplyA, product, OrderStatus.PENDING);
        Order orderB = createOrder(bA, supplyB, product, OrderStatus.DELIVERED);

        Payment paymentA = createPayment(orderA, fA, bA, PaymentStatus.SUCCESSFUL);
        Payment paymentA2 = createPayment(orderA2, fA, bA, PaymentStatus.SUCCESSFUL);
        Payment createdPaymentA2 = createPayment(orderA2, fA, bA, PaymentStatus.CREATED);
        Payment paymentB = createPayment(orderB, fB, bA, PaymentStatus.SUCCESSFUL);

        return new ActorBundle(
                fA, fB, bA, product,
                supplyA, supplyAExtra, supplyB,
                orderA, orderA2, pendingOrderA, orderB,
                paymentA, paymentA2, createdPaymentA2, paymentB,
                token(uFA, raFA), token(uFB, raFB),
                token(uBA, raBA), token(uBB, raBB), token(uAdmin, raAdmin)
        );
    }

    private User createUser(String name) {
        long n = SEQ.incrementAndGet();
        User u = new User();
        u.setFullName(name);
        u.setMobileNumber("+91" + n);
        u.setEmail("m10a." + n + "@example.com");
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

    private SupplyListing createVerifiedSupply(Farmer farmer, Product product) {
        SupplyListing s = new SupplyListing();
        s.setFarmer(farmer);
        s.setProduct(product);
        s.setQuantityAvailable(new BigDecimal("100.000"));
        s.setQuantityReserved(BigDecimal.ZERO);
        s.setUnit(QuantityUnit.KG);
        s.setExpectedPricePerUnit(new BigDecimal("30.00"));
        s.setQuality(QualityGrade.A);
        s.setLocation(farmer.getFarmLocation());
        s.setAvailableFrom(LocalDate.now());
        s.setAvailableUntil(LocalDate.now().plusDays(15));
        s.setStatus(SupplyStatus.AVAILABLE);
        s.setVerificationStatus(SupplyEvidenceStatus.EVIDENCE_ACCEPTED);
        s.setVerifiedAt(Instant.now());
        return supplyRepository.save(s);
    }

    private Order createOrder(Buyer buyer, SupplyListing supply, Product product, OrderStatus status) {
        Order o = new Order();
        o.setOrderNumber("KN-10A-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase());
        o.setBuyer(buyer);
        o.setSubtotal(new BigDecimal("1500.00"));
        o.setLogisticsFee(BigDecimal.ZERO);
        o.setTotalAmount(new BigDecimal("1500.00"));
        o.setCurrency("INR");
        o.setDeliveryAddressSnapshot("Mandi Gate");
        o.setStatus(status);
        o.setPlacedAt(Instant.now());
        o = orderRepository.save(o);

        OrderItem item = new OrderItem();
        item.setOrder(o);
        item.setSupplyListing(supply);
        item.setProduct(product);
        item.setProductNameSnapshot(product.getName());
        item.setQualityGradeSnapshot(QualityGrade.A);
        item.setQuantity(new BigDecimal("50.000"));
        item.setUnit(QuantityUnit.KG);
        item.setUnitPrice(new BigDecimal("30.00"));
        item.setLineTotal(new BigDecimal("1500.00"));
        orderItemRepository.save(item);
        o.getItems().add(item);
        return orderRepository.save(o);
    }

    private Payment createPayment(Order order, Farmer farmer, Buyer buyer, PaymentStatus status) {
        Payment p = new Payment();
        p.setPaymentReference("PAY-10A-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        p.setOrder(order);
        p.setFarmer(farmer);
        p.setBuyer(buyer);
        p.setGrossOrderAmount(new BigDecimal("1500.00"));
        p.setPaymentAmount(new BigDecimal("1500.00"));
        p.setCurrency("INR");
        p.setStatus(status);
        return paymentRepository.save(p);
    }

    private String token(User u, RoleAccount ra) {
        return jwtService.generateAccessToken(
                u.getId(), ra.getId(), ra.getRole().name(), u.getTokenVersion(),
                authorityResolver.resolveAuthorities(ra.getRole().name()));
    }

    private record ActorBundle(
            Farmer farmerA, Farmer farmerB, Buyer buyer, Product product,
            SupplyListing supplyA, SupplyListing supplyAExtra, SupplyListing supplyB,
            Order orderA, Order orderA2, Order pendingOrderA, Order orderB,
            Payment paymentA, Payment paymentA2, Payment createdPaymentA2, Payment paymentB,
            String farmerAToken, String farmerBToken, String buyerToken, String otherBuyerToken, String adminToken
    ) {}
}
