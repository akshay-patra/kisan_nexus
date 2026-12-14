package com.kisannexus.authorization;

import com.kisannexus.buyers.Buyer;
import com.kisannexus.buyers.BuyerRepository;
import com.kisannexus.common.enums.*;
import com.kisannexus.farmers.Farmer;
import com.kisannexus.farmers.FarmerRepository;
import com.kisannexus.matching.Match;
import com.kisannexus.matching.MatchRepository;
import com.kisannexus.orders.*;
import com.kisannexus.products.Product;
import com.kisannexus.products.ProductRepository;
import com.kisannexus.requirements.BuyerRequirement;
import com.kisannexus.requirements.RequirementRepository;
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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class Milestone10DRemainingWorkflowsIntegrationTest {

    private static final AtomicLong SEQ = new AtomicLong(9880000000L);
    private static final byte[] VALID_JPEG_1 = new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0x00, 0x10, 0x4A, 0x46, 0x01};
    private static final byte[] VALID_JPEG_2 = new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0x00, 0x10, 0x4A, 0x46, 0x02};
    private static final byte[] VALID_PDF = "%PDF-1.4\n1 0 obj\n<<>>\nendobj\n".getBytes(StandardCharsets.UTF_8);

    @Autowired private WebApplicationContext context;
    @Autowired private UserRepository userRepository;
    @Autowired private RoleAccountRepository roleAccountRepository;
    @Autowired private FarmerRepository farmerRepository;
    @Autowired private BuyerRepository buyerRepository;
    @Autowired private ProductRepository productRepository;
    @Autowired private SupplyRepository supplyRepository;
    @Autowired private RequirementRepository requirementRepository;
    @Autowired private MatchRepository matchRepository;
    @Autowired private OrderRepository orderRepository;
    @Autowired private OrderItemRepository orderItemRepository;
    @Autowired private JwtService jwtService;
    @Autowired private AuthorityResolver authorityResolver;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private ObjectMapper objectMapper;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @Test
    void test10D1_customProductNamePreservedOverCatalogFirstOptionAndStaleProductId() throws Exception {
        User fUser = createUser("10D1 Farmer");
        RoleAccount fRole = createRole(fUser, UserRole.FARMER);
        createFarmer(fRole, "Satara");
        Product catalogFirst = createProduct("CatalogFirstTomato-" + System.nanoTime(), "Vegetables");

        String customName1 = "Organic Kashmiri Kesar " + System.nanoTime();
        mockMvc.perform(post("/api/farmer/supply-portal")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(fUser, fRole))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productName\":\"" + customName1
                                + "\",\"quantityAvailable\":10,\"unit\":\"KG\",\"expectedPricePerUnit\":250,\"quality\":\"A\",\"saveAsDraft\":true}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.productName").value(customName1));

        // Even if a stale catalog productId is sent alongside a distinct custom productName, custom name wins
        String customName2 = "Black Wheat Heritage " + System.nanoTime();
        mockMvc.perform(post("/api/farmer/supply-portal")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(fUser, fRole))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":" + catalogFirst.getId()
                                + ",\"productName\":\"" + customName2
                                + "\",\"quantityAvailable\":5,\"unit\":\"QUINTAL\",\"expectedPricePerUnit\":3200,\"quality\":\"A\",\"saveAsDraft\":true}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.productName").value(customName2));

        // Selecting a predefined productId uses the catalog entry
        mockMvc.perform(post("/api/farmer/supply-portal")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(fUser, fRole))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":" + catalogFirst.getId()
                                + ",\"quantityAvailable\":15,\"unit\":\"KG\",\"expectedPricePerUnit\":35,\"quality\":\"A\",\"saveAsDraft\":true}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.productId").value(catalogFirst.getId()));
    }

    @Test
    void test10D2_captureSessionSupplyBindingNonceValidationAndReplayRejection() throws Exception {
        User fUser = createUser("10D2 Farmer");
        RoleAccount fRole = createRole(fUser, UserRole.FARMER);
        Farmer farmer = createFarmer(fRole, "Nashik");
        Product prod = createProduct("Grape10D2-" + System.nanoTime(), "Fruits");

        SupplyListing supplyA = createSupply(farmer, prod, SupplyStatus.DRAFT, new BigDecimal("20.000"));
        SupplyListing supplyB = createSupply(farmer, prod, SupplyStatus.DRAFT, new BigDecimal("20.000"));

        // Creating session without supplyListingId fails (400)
        mockMvc.perform(post("/api/farmer/supply-portal/capture-sessions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(fUser, fRole))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());

        MvcResult sessRes = mockMvc.perform(post("/api/farmer/supply-portal/capture-sessions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(fUser, fRole))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"supplyListingId\":" + supplyA.getId() + "}"))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode sessJson = objectMapper.readTree(sessRes.getResponse().getContentAsString());
        String sessionToken = sessJson.get("sessionToken").asString();
        String challengeNonce = sessJson.get("challengeNonce").asString();

        MockMultipartFile jpg1 = new MockMultipartFile("files", "cam1.jpg", "image/jpeg", VALID_JPEG_1);

        // Wrong supply ID rejected (403 Forbidden)
        mockMvc.perform(multipart("/api/farmer/supply-portal/" + supplyB.getId() + "/evidence")
                        .file(jpg1)
                        .param("sessionToken", sessionToken)
                        .param("challengeNonce", challengeNonce)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(fUser, fRole)))
                .andExpect(status().isForbidden());

        // Missing or wrong challengeNonce rejected (400 Bad Request)
        mockMvc.perform(multipart("/api/farmer/supply-portal/" + supplyA.getId() + "/evidence")
                        .file(jpg1)
                        .param("sessionToken", sessionToken)
                        .param("challengeNonce", "forged-nonce")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(fUser, fRole)))
                .andExpect(status().isBadRequest());

        // Valid supply + session + nonce succeeds (201)
        mockMvc.perform(multipart("/api/farmer/supply-portal/" + supplyA.getId() + "/evidence")
                        .file(jpg1)
                        .param("sessionToken", sessionToken)
                        .param("challengeNonce", challengeNonce)
                        .param("evidenceSource", "CAMERA_CAPTURE")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(fUser, fRole)))
                .andExpect(status().isCreated());

        // Replay of consumed session/nonce rejected (400 Bad Request)
        MockMultipartFile jpg2 = new MockMultipartFile("files", "cam2.jpg", "image/jpeg", VALID_JPEG_2);
        mockMvc.perform(multipart("/api/farmer/supply-portal/" + supplyA.getId() + "/evidence")
                        .file(jpg2)
                        .param("sessionToken", sessionToken)
                        .param("challengeNonce", challengeNonce)
                        .param("evidenceSource", "CAMERA_CAPTURE")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(fUser, fRole)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void test10D3_mixedCameraAndUploadBatchPreservesIndividualMetadataAndValidatesTimestamps() throws Exception {
        User fUser = createUser("10D3 Farmer");
        RoleAccount fRole = createRole(fUser, UserRole.FARMER);
        Farmer farmer = createFarmer(fRole, "Pune");
        Product prod = createProduct("Mango10D3-" + System.nanoTime(), "Fruits");
        SupplyListing supply = createSupply(farmer, prod, SupplyStatus.DRAFT, new BigDecimal("30.000"));

        MvcResult sessRes = mockMvc.perform(post("/api/farmer/supply-portal/capture-sessions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(fUser, fRole))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"supplyListingId\":" + supply.getId() + "}"))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode sessJson = objectMapper.readTree(sessRes.getResponse().getContentAsString());
        String sessionToken = sessJson.get("sessionToken").asString();
        String challengeNonce = sessJson.get("challengeNonce").asString();

        Instant camTime = Instant.now();
        Instant uploadTime = Instant.now().minus(2, ChronoUnit.HOURS);

        MockMultipartFile camFile = new MockMultipartFile("files", "live-frame.jpg", "image/jpeg", VALID_JPEG_1);
        MockMultipartFile uploadFile = new MockMultipartFile("files", "warehouse.jpg", "image/jpeg", VALID_JPEG_2);

        // Future timestamp rejected (400 Bad Request)
        mockMvc.perform(multipart("/api/farmer/supply-portal/" + supply.getId() + "/evidence")
                        .file(camFile)
                        .param("sessionToken", sessionToken)
                        .param("challengeNonce", challengeNonce)
                        .param("fileSources", "CAMERA_CAPTURE")
                        .param("fileCapturedAts", Instant.now().plus(20, ChronoUnit.MINUTES).toString())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(fUser, fRole)))
                .andExpect(status().isBadRequest());

        // Mixed batch preserves exact per-item sources and timestamps and flags cameraCaptureEvidenceRecorded=true
        mockMvc.perform(multipart("/api/farmer/supply-portal/" + supply.getId() + "/evidence")
                        .file(camFile)
                        .file(uploadFile)
                        .param("sessionToken", sessionToken)
                        .param("challengeNonce", challengeNonce)
                        .param("fileSources", "CAMERA_CAPTURE", "FILE_UPLOAD")
                        .param("fileCapturedAts", camTime.toString(), uploadTime.toString())
                        .param("latitude", "18.5204")
                        .param("longitude", "73.8567")
                        .param("locationSource", "BROWSER_GPS")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(fUser, fRole)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.supply.trustSignals.cameraCaptureEvidenceRecorded").value(true))
                .andExpect(jsonPath("$.supply.images", hasSize(2)))
                .andExpect(jsonPath("$.supply.images[0].evidenceSource").value("CAMERA_CAPTURE"))
                .andExpect(jsonPath("$.supply.images[1].evidenceSource").value("FILE_UPLOAD"));
    }

    @Test
    void test10D4_expiredAndExhaustedMatchesBecomeExpiredAndNonActionableWithoutDeletingHistory() throws Exception {
        User fUser = createUser("10D4 Farmer");
        RoleAccount fRole = createRole(fUser, UserRole.FARMER);
        Farmer farmer = createFarmer(fRole, "Nagpur");

        User bUser = createUser("10D4 Buyer");
        RoleAccount bRole = createRole(bUser, UserRole.BUYER);
        Buyer buyer = createBuyer(bRole, "OrangeCo 10D4");

        Product prod = createProduct("Orange10D4-" + System.nanoTime(), "Fruits");
        SupplyListing exhaustedSupply = createSupply(farmer, prod, SupplyStatus.AVAILABLE, new BigDecimal("50.000"));
        exhaustedSupply.setQuantityReserved(new BigDecimal("50.000")); // remaining = 0
        exhaustedSupply = supplyRepository.save(exhaustedSupply);

        BuyerRequirement req = createRequirement(buyer, prod, RequirementStatus.OPEN, LocalDate.now().plusDays(7));

        Match match = new Match();
        match.setRequirement(req);
        match.setSupplyListing(exhaustedSupply);
        match.setMatchedQuantity(new BigDecimal("50.000"));
        match.setUnit(QuantityUnit.KG);
        match.setScore(new BigDecimal("88.00"));
        match.setMatchTier(MatchTier.STRONG_MATCH);
        match.setMatchStatus(MatchStatus.SUGGESTED);
        match.setExplanation("Matched before stock reserved");
        match = matchRepository.save(match);

        // Dashboard omits non-actionable matches; match detail marks EXPIRED while preserving historical record
        mockMvc.perform(get("/api/farmer/dashboard")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(fUser, fRole)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.matches", hasSize(0)));

        mockMvc.perform(get("/api/farmer/marketplace/matches/" + match.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(fUser, fRole)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.match.matchStatus").value("EXPIRED"));

        assertTrue(matchRepository.findById(match.getId()).isPresent());

        // Inquiries & formal offers on exhausted supply fail (409 Conflict)
        mockMvc.perform(post("/api/farmer/stage7/offers")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(fUser, fRole))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"requirementId\":" + req.getId()
                                + ",\"supplyListingId\":" + exhaustedSupply.getId()
                                + ",\"offeredQuantity\":10,\"unit\":\"KG\",\"offeredPricePerUnit\":45}"))
                // Commented by agent, reason: ensureOfferableSupply from feature/Design throws IllegalStateException (409 Conflict) for exhausted supply, matching line 285 comment
                // .andExpect(status().isBadRequest());
                // End commented by agent
                .andExpect(status().isConflict());
    }

    @Test
    void test10D5_formalOfferCreationValidatesRelationshipsAndPreventsDuplicateSubmissions() throws Exception {
        User fUserA = createUser("10D5 Farmer A");
        RoleAccount fRoleA = createRole(fUserA, UserRole.FARMER);
        Farmer farmerA = createFarmer(fRoleA, "Pune");

        User fUserB = createUser("10D5 Farmer B");
        RoleAccount fRoleB = createRole(fUserB, UserRole.FARMER);
        Farmer farmerB = createFarmer(fRoleB, "Nashik");

        User bUser = createUser("10D5 Buyer");
        RoleAccount bRole = createRole(bUser, UserRole.BUYER);
        Buyer buyer = createBuyer(bRole, "Sahyadri Mart");

        Product wheat = createProduct("Wheat10D5-" + System.nanoTime(), "Grains");
        Product onion = createProduct("Onion10D5-" + System.nanoTime(), "Vegetables");

        SupplyListing supplyA = createSupply(farmerA, wheat, SupplyStatus.AVAILABLE, new BigDecimal("500.000"));
        SupplyListing supplyB = createSupply(farmerB, wheat, SupplyStatus.AVAILABLE, new BigDecimal("500.000"));
        SupplyListing supplyOnion = createSupply(farmerA, onion, SupplyStatus.AVAILABLE, new BigDecimal("500.000"));
        BuyerRequirement reqWheat = createRequirement(buyer, wheat, RequirementStatus.OPEN, LocalDate.now().plusDays(8));

        // Product mismatch rejected (400)
        mockMvc.perform(post("/api/farmer/stage7/offers")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(fUserA, fRoleA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"requirementId\":" + reqWheat.getId()
                                + ",\"supplyListingId\":" + supplyOnion.getId()
                                + ",\"offeredQuantity\":100,\"unit\":\"KG\",\"offeredPricePerUnit\":30}"))
                .andExpect(status().isBadRequest());

        // Cross-farmer supply forbidden (403)
        mockMvc.perform(post("/api/farmer/stage7/offers")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(fUserA, fRoleA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"requirementId\":" + reqWheat.getId()
                                + ",\"supplyListingId\":" + supplyB.getId()
                                + ",\"offeredQuantity\":100,\"unit\":\"KG\",\"offeredPricePerUnit\":30}"))
                .andExpect(status().isForbidden());

        // Valid formal offer created (201) and visible to buyer & farmer
        mockMvc.perform(post("/api/farmer/stage7/offers")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(fUserA, fRoleA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"requirementId\":" + reqWheat.getId()
                                + ",\"supplyListingId\":" + supplyA.getId()
                                + ",\"offeredQuantity\":100,\"unit\":\"KG\",\"offeredPricePerUnit\":32.50,\"message\":\"Firm quote\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.initiatedBy").value("FARMER"));

        mockMvc.perform(get("/api/buyer/stage7/offers")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(bUser, bRole)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(1))));

        // Duplicate active offer blocked (409 Conflict)
        mockMvc.perform(post("/api/farmer/stage7/offers")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(fUserA, fRoleA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"requirementId\":" + reqWheat.getId()
                                + ",\"supplyListingId\":" + supplyA.getId()
                                + ",\"offeredQuantity\":100,\"unit\":\"KG\",\"offeredPricePerUnit\":32.50}"))
                .andExpect(status().isConflict());
    }

    @Test
    void test10D6_and_10D7_orderLifecycleSyncAndAuthorizedPrivateDownloads() throws Exception {
        User fUserA = createUser("10D67 Farmer A");
        RoleAccount fRoleA = createRole(fUserA, UserRole.FARMER);
        Farmer farmerA = createFarmer(fRoleA, "Pune");

        User fUserB = createUser("10D67 Farmer B");
        RoleAccount fRoleB = createRole(fUserB, UserRole.FARMER);
        createFarmer(fRoleB, "Solapur");

        User bUser = createUser("10D67 Buyer");
        RoleAccount bRole = createRole(bUser, UserRole.BUYER);
        Buyer buyer = createBuyer(bRole, "Deccan Grocers");

        Product prod = createProduct("Soy10D6-" + System.nanoTime(), "Pulses");
        SupplyListing supplyA = createSupply(farmerA, prod, SupplyStatus.AVAILABLE, new BigDecimal("200.000"));
        Order order = createOrder(buyer, supplyA, prod, OrderStatus.CONFIRMED);
        Order onHoldOrder = createOrder(buyer, supplyA, prod, OrderStatus.ON_HOLD);

        // 10D.6: schedulePickup records PICKUP_CONFIRMED (NOT PICKUP_STARTED)
        mockMvc.perform(put("/api/farmer/stage7/orders/" + order.getId() + "/pickup")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(fUserA, fRoleA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"plannedPickupAt\":\"" + Instant.now().plus(1, ChronoUnit.DAYS)
                                + "\",\"pickupWindow\":\"08:00-11:00\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PICKUP_SCHEDULED"))
                // Commented by agent, reason: feature/Design Stage 9 pickup coordination records PICKUP_CONFIRMED when farmer schedules pickup
                // .andExpect(jsonPath("$.shipment.events[0].eventType").value("PICKUP_SCHEDULED"));
                // End commented by agent
                .andExpect(jsonPath("$.shipment.events[0].eventType").value("PICKUP_CONFIRMED"));

        // PICKUP_SCHEDULED -> DELIVERED milestone advances cleanly and stores delivery proof
        MockMultipartFile proofPdf = new MockMultipartFile("proofFile", "delivery.pdf", "application/pdf", VALID_PDF);
        mockMvc.perform(multipart("/api/farmer/stage7/orders/" + order.getId() + "/milestones")
                        .file(proofPdf)
                        .param("eventType", "DELIVERED")
                        .param("locationText", "Buyer Gate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(fUserA, fRoleA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DELIVERED"))
                .andExpect(jsonPath("$.shipment.hasDeliveryProof").value(true));

        // Backward PICKED_UP milestone or schedule-pickup after DELIVERED rejected (409)
        mockMvc.perform(post("/api/farmer/stage7/orders/" + order.getId() + "/milestones")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(fUserA, fRoleA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"eventType\":\"PICKED_UP\"}"))
                .andExpect(status().isConflict());

        mockMvc.perform(put("/api/farmer/stage7/orders/" + order.getId() + "/pickup")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(fUserA, fRoleA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"plannedPickupAt\":\"" + Instant.now().plus(2, ChronoUnit.DAYS)
                                + "\",\"pickupWindow\":\"10:00-12:00\"}"))
                .andExpect(status().isConflict());

        // Orders dashboard includes ON_HOLD in attentionRequired
        mockMvc.perform(get("/api/farmer/stage7/orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(fUserA, fRoleA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.attentionRequired").value(1));

        // 10D.7: Private downloads across delivery proof, issue evidence, chat & ticket attachments
        mockMvc.perform(get("/api/farmer/stage7/orders/" + order.getId() + "/delivery-proof")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(fUserA, fRoleA)))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF));
        mockMvc.perform(get("/api/farmer/stage7/orders/" + order.getId() + "/delivery-proof")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(fUserB, fRoleB)))
                .andExpect(status().isForbidden());

        MockMultipartFile issuePdf = new MockMultipartFile("evidenceFile", "damage.pdf", "application/pdf", VALID_PDF);
        MvcResult issueRes = mockMvc.perform(multipart("/api/farmer/stage7/orders/" + order.getId() + "/issues")
                        .file(issuePdf)
                        .param("category", "DAMAGED_PRODUCE")
                        .param("description", "Crate bent during transit")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(fUserA, fRoleA)))
                .andExpect(status().isCreated())
                .andReturn();
        long issueId = objectMapper.readTree(issueRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(get("/api/farmer/stage7/issues/" + issueId + "/evidence")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(fUserA, fRoleA)))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF));
        mockMvc.perform(get("/api/farmer/stage7/issues/" + issueId + "/evidence")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(fUserB, fRoleB)))
                .andExpect(status().isForbidden());

        // Conversation message attachment
        MvcResult convRes = mockMvc.perform(post("/api/farmer/stage9/conversations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(fUserA, fRoleA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"counterpartyId\":" + buyer.getId() + ",\"orderId\":" + onHoldOrder.getId() + ",\"subject\":\"Invoice copy\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        long convId = objectMapper.readTree(convRes.getResponse().getContentAsString()).get("id").asLong();
        MockMultipartFile chatPdf = new MockMultipartFile("attachment", "slip.pdf", "application/pdf", VALID_PDF);
        MvcResult msgRes = mockMvc.perform(multipart("/api/farmer/stage9/conversations/" + convId + "/messages")
                        .file(chatPdf)
                        .param("body", "Attached dispatch slip")
                        .param("idempotencyKey", "msg-10d-" + System.nanoTime())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(fUserA, fRoleA)))
                .andExpect(status().isCreated())
                .andReturn();
        long msgId = objectMapper.readTree(msgRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(get("/api/farmer/stage9/messages/" + msgId + "/attachment")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(fUserA, fRoleA)))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF));
        mockMvc.perform(get("/api/farmer/stage9/messages/" + msgId + "/attachment")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(fUserB, fRoleB)))
                .andExpect(status().isForbidden());

        // Support ticket reply attachment
        MvcResult tktRes = mockMvc.perform(post("/api/farmer/stage9/tickets")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(fUserA, fRoleA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"category\":\"DELIVERY\",\"relatedOrderId\":" + order.getId()
                                + ",\"subject\":\"Proof review\",\"description\":\"Need acknowledgement\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        long ticketId = objectMapper.readTree(tktRes.getResponse().getContentAsString()).get("id").asLong();
        MockMultipartFile tktPdf = new MockMultipartFile("attachment", "receipt.pdf", "application/pdf", VALID_PDF);
        MvcResult replyRes = mockMvc.perform(multipart("/api/farmer/stage9/tickets/" + ticketId + "/reply")
                        .file(tktPdf)
                        .param("message", "Attached receipt")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(fUserA, fRoleA)))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode replyMsgs = objectMapper.readTree(replyRes.getResponse().getContentAsString()).get("messages");
        long tktMsgId = replyMsgs.get(replyMsgs.size() - 1).get("id").asLong();

        mockMvc.perform(get("/api/farmer/stage9/tickets/messages/" + tktMsgId + "/attachment")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(fUserA, fRoleA)))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF));
        mockMvc.perform(get("/api/farmer/stage9/tickets/messages/" + tktMsgId + "/attachment")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(fUserB, fRoleB)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/farmer/stage9/tickets/messages/" + tktMsgId + "/attachment"))
                .andExpect(status().isUnauthorized());
    }

    private User createUser(String name) {
        long n = SEQ.incrementAndGet();
        User u = new User();
        u.setFullName(name);
        u.setMobileNumber("+91" + n);
        u.setEmail("m10d." + n + "@example.com");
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
        b.setRegisteredLocation("Pune");
        b.setDeliveryLocation("Pune");
        b.setVerificationStatus(VerificationStatus.VERIFIED);
        b.setProfilePublic(true);
        return buyerRepository.save(b);
    }

    private Product createProduct(String name, String category) {
        Product p = new Product();
        p.setName(name);
        p.setCategory(category);
        p.setBaseUnit(QuantityUnit.KG);
        p.setActive(true);
        return productRepository.save(p);
    }

    private SupplyListing createSupply(Farmer farmer, Product product, SupplyStatus status, BigDecimal qty) {
        SupplyListing s = new SupplyListing();
        s.setFarmer(farmer);
        s.setProduct(product);
        s.setQuantityAvailable(qty);
        s.setQuantityReserved(BigDecimal.ZERO);
        s.setUnit(QuantityUnit.KG);
        s.setExpectedPricePerUnit(new BigDecimal("40.00"));
        s.setQuality(QualityGrade.A);
        s.setLocation("Pune");
        s.setAvailableFrom(LocalDate.now());
        s.setAvailableUntil(LocalDate.now().plusDays(15));
        s.setStatus(status);
        s.setVerificationStatus(com.kisannexus.common.enums.SupplyEvidenceStatus.EVIDENCE_ACCEPTED);
        return supplyRepository.save(s);
    }

    private BuyerRequirement createRequirement(Buyer buyer, Product prod, RequirementStatus status, LocalDate requiredBy) {
        BuyerRequirement r = new BuyerRequirement();
        r.setBuyer(buyer);
        r.setProduct(prod);
        r.setRequestedQuantity(new BigDecimal("100.000"));
        r.setUnit(QuantityUnit.KG);
        r.setTargetPricePerUnit(new BigDecimal("38.00"));
        r.setMinQuality(QualityGrade.A);
        r.setDeliveryLocation("Pune");
        r.setRequiredBy(requiredBy);
        r.setStatus(status);
        return requirementRepository.save(r);
    }

    private Order createOrder(Buyer buyer, SupplyListing supply, Product prod, OrderStatus status) {
        Order o = new Order();
        o.setOrderNumber("KN-10D-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase());
        o.setBuyer(buyer);
        o.setSubtotal(new BigDecimal("1000.00"));
        o.setLogisticsFee(BigDecimal.ZERO);
        o.setTotalAmount(new BigDecimal("1000.00"));
        o.setCurrency("INR");
        o.setDeliveryAddressSnapshot("Pune APMC");
        o.setStatus(status);
        o.setPlacedAt(Instant.now());
        o = orderRepository.save(o);

        OrderItem item = new OrderItem();
        item.setOrder(o);
        item.setSupplyListing(supply);
        item.setProduct(prod);
        item.setProductNameSnapshot(prod.getName());
        item.setQualityGradeSnapshot(QualityGrade.A);
        item.setQuantity(new BigDecimal("25.000"));
        item.setUnit(QuantityUnit.KG);
        item.setUnitPrice(new BigDecimal("40.00"));
        item.setLineTotal(new BigDecimal("1000.00"));
        orderItemRepository.save(item);
        o.getItems().add(item);
        return orderRepository.save(o);
    }

    private String token(User u, RoleAccount ra) {
        return jwtService.generateAccessToken(
                u.getId(), ra.getId(), ra.getRole().name(), u.getTokenVersion(),
                authorityResolver.resolveAuthorities(ra.getRole().name()));
    }
}
