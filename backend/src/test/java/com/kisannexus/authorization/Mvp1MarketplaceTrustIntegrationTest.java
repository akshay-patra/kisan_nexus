package com.kisannexus.authorization;

import com.kisannexus.buyers.Buyer;
import com.kisannexus.buyers.BuyerRepository;
import com.kisannexus.common.enums.*;
import com.kisannexus.farmers.Farmer;
import com.kisannexus.farmers.FarmerRepository;
import com.kisannexus.matching.SupplyMatchingService;
import com.kisannexus.orders.BuyerOffer;
import com.kisannexus.orders.BuyerOfferRepository;
import com.kisannexus.orders.Order;
import com.kisannexus.orders.OrderRepository;
import com.kisannexus.products.Product;
import com.kisannexus.products.ProductRepository;
import com.kisannexus.requirements.BuyerRequirement;
import com.kisannexus.requirements.RequirementRepository;
import com.kisannexus.security.AuthorityResolver;
import com.kisannexus.security.JwtService;
import com.kisannexus.supply.SupplyListing;
import com.kisannexus.supply.SupplyRepository;
import com.kisannexus.supply.SupplyReservationService;
import com.kisannexus.supply.SupplyStatusHistoryRepository;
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
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
// Commented by agent, reason: Unused import reported by Java language server
// import tools.jackson.databind.JsonNode;
// End commented by agent
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
class Mvp1MarketplaceTrustIntegrationTest {

    private static final AtomicLong SEQ = new AtomicLong(9660000000L);

    @Autowired private WebApplicationContext context;
    @Autowired private UserRepository userRepository;
    @Autowired private RoleAccountRepository roleAccountRepository;
    @Autowired private FarmerRepository farmerRepository;
    @Autowired private BuyerRepository buyerRepository;
    @Autowired private ProductRepository productRepository;
    @Autowired private SupplyRepository supplyRepository;
    @Autowired private SupplyStatusHistoryRepository supplyStatusHistoryRepository;
    @Autowired private RequirementRepository requirementRepository;
    @Autowired private BuyerOfferRepository offerRepository;
    @Autowired private OrderRepository orderRepository;
    @Autowired private SupplyReservationService supplyReservationService;
    @Autowired private SupplyMatchingService supplyMatchingService;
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
    void legacyCreateSupplyBypassIsClosedAndUnverifiedOrFailedSuppliesAreBlockedEverywhere() throws Exception {
        FarmerActor farmer = createFarmerActor("MVP1 Trust Farmer");
        BuyerActor buyer = createBuyerActor("MVP1 Trust Buyer");
        AdminActor admin = createAdminActor("MVP1 Trust Admin");

        Product crop = createProduct("Pomegranate-" + System.nanoTime(), "Fruits");

        // 1. Legacy POST /api/farmer/supply creates PENDING_VERIFICATION / NOT_SUBMITTED (not AVAILABLE)
        MvcResult createRes = mockMvc.perform(post("/api/farmer/supply")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmer.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "productId": %d,
                                  "quantityAvailable": 200.000,
                                  "unit": "KG",
                                  "expectedPricePerUnit": 90.00,
                                  "quality": "A",
                                  "location": "Solapur"
                                }
                                """.formatted(crop.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING_VERIFICATION"))
                .andReturn();
        Long legacySupplyId = objectMapper.readTree(createRes.getResponse().getContentAsString()).get("id").asLong();

        // Excluded from public & buyer marketplace APIs, buyer dashboard, matching, and offer creation
        mockMvc.perform(get("/api/marketplace/supply")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyer.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == " + legacySupplyId + ")]", hasSize(0)));

        mockMvc.perform(get("/api/buyer/marketplace/supplies")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyer.token())
                        .param("q", crop.getName()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));

        mockMvc.perform(post("/api/buyer/stage7/offers")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyer.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "supplyListingId": %d,
                                  "offeredQuantity": 10,
                                  "unit": "KG",
                                  "offeredPricePerUnit": 85
                                }
                                """.formatted(legacySupplyId)))
                .andExpect(status().isConflict());

        // 2. Listing marked AVAILABLE in DB but UNDER_REVIEW / EVIDENCE_REJECTED / FAILED inspection is still blocked everywhere
        SupplyListing failedInspection = createSupply(farmer.farmer(), crop, SupplyStatus.AVAILABLE,
                new BigDecimal("100.000"), QuantityUnit.KG, "80.00",
                SupplyEvidenceStatus.EVIDENCE_ACCEPTED, InspectionStatus.FAILED);
        SupplyListing underReview = createSupply(farmer.farmer(), crop, SupplyStatus.AVAILABLE,
                new BigDecimal("100.000"), QuantityUnit.KG, "80.00",
                SupplyEvidenceStatus.UNDER_REVIEW, InspectionStatus.PASSED);

        mockMvc.perform(get("/api/buyer/marketplace/supplies")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyer.token())
                        .param("q", crop.getName()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));

        mockMvc.perform(get("/api/buyer/dashboard/overview")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyer.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recommendedSupplies[?(@.supplyListingId == " + failedInspection.getId() + ")]", hasSize(0)))
                .andExpect(jsonPath("$.recommendedSupplies[?(@.supplyListingId == " + underReview.getId() + ")]", hasSize(0)));

        assertFalse(supplyMatchingService.isSupplyEligibleForMatching(failedInspection, LocalDate.now()));
        assertFalse(supplyMatchingService.isSupplyEligibleForMatching(underReview, LocalDate.now()));

        authenticate(buyer.user().getId(), buyer.role().getId(), UserRole.BUYER);
        try {
            assertThrows(IllegalStateException.class, () ->
                    supplyReservationService.reserveSupply(failedInspection.getId(), new BigDecimal("5.000"), QuantityUnit.KG));
            assertThrows(IllegalStateException.class, () ->
                    supplyReservationService.reserveSupply(underReview.getId(), new BigDecimal("5.000"), QuantityUnit.KG));
        } finally {
            SecurityContextHolder.clearContext();
        }

        // Admin cannot force-moderate unverified or failed listings to AVAILABLE
        mockMvc.perform(patch("/api/admin/supply/" + legacySupplyId + "/moderate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"AVAILABLE\"}"))
                .andExpect(status().isConflict());

        mockMvc.perform(patch("/api/admin/supply/" + failedInspection.getId() + "/moderate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"AVAILABLE\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void safeListingUpdatesAndAdminVerificationTransitionsEnforceIntegrity() throws Exception {
        FarmerActor farmer = createFarmerActor("MVP1 Safe Edit Farmer");
        AdminActor admin = createAdminActor("MVP1 Verify Admin");
        BuyerActor buyer = createBuyerActor("MVP1 Safe Edit Buyer");

        Product crop = createProduct("Grapes-" + System.nanoTime(), "Fruits");

        // Draft listing cannot be verified directly
        SupplyListing draft = createSupply(farmer.farmer(), crop, SupplyStatus.DRAFT,
                new BigDecimal("100.000"), QuantityUnit.KG, "60.00",
                SupplyEvidenceStatus.NOT_SUBMITTED, InspectionStatus.NOT_INSPECTED);
        mockMvc.perform(patch("/api/admin/supply/" + draft.getId() + "/verify")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"verificationStatus\":\"EVIDENCE_ACCEPTED\",\"inspectionStatus\":\"PASSED\"}"))
                .andExpect(status().isConflict());

        // Pending listing without image and without PASSED inspection cannot be accepted
        SupplyListing pendingNoEvidence = createSupply(farmer.farmer(), crop, SupplyStatus.PENDING_VERIFICATION,
                new BigDecimal("100.000"), QuantityUnit.KG, "60.00",
                SupplyEvidenceStatus.NOT_SUBMITTED, InspectionStatus.NOT_INSPECTED);
        mockMvc.perform(patch("/api/admin/supply/" + pendingNoEvidence.getId() + "/verify")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"verificationStatus\":\"EVIDENCE_ACCEPTED\"}"))
                .andExpect(status().isConflict());

        // Passing physical inspection allows verification to AVAILABLE
        mockMvc.perform(patch("/api/admin/supply/" + pendingNoEvidence.getId() + "/verify")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"verificationStatus\":\"EVIDENCE_ACCEPTED\",\"inspectionStatus\":\"PASSED\",\"remarks\":\"Inspector approved\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("AVAILABLE"))
                .andExpect(jsonPath("$.verificationStatus").value("EVIDENCE_ACCEPTED"));

        // Material edit on unreserved AVAILABLE listing moves status back to PENDING_VERIFICATION & clears verifiedAt
        mockMvc.perform(put("/api/farmer/supply-portal/" + pendingNoEvidence.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmer.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"expectedPricePerUnit\":72.00}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING_VERIFICATION"))
                .andExpect(jsonPath("$.verificationStatus").value("UNDER_REVIEW"));

        SupplyListing reloadedAfterEdit = supplyRepository.findById(pendingNoEvidence.getId()).orElseThrow();
        assertNull(reloadedAfterEdit.getVerifiedAt());
        assertFalse(supplyStatusHistoryRepository.findBySupplyListingIdOrderByChangedAtDesc(pendingNoEvidence.getId()).isEmpty());

        // Hidden from marketplace after material edit
        mockMvc.perform(get("/api/buyer/marketplace/supplies")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyer.token())
                        .param("q", crop.getName()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));

        // Listing with active reservation blocks price/unit/quality edits and Admin rejection
        SupplyListing reservedSupply = createSupply(farmer.farmer(), crop, SupplyStatus.PARTIALLY_ALLOCATED,
                new BigDecimal("100.000"), QuantityUnit.KG, "55.00",
                SupplyEvidenceStatus.EVIDENCE_ACCEPTED, InspectionStatus.PASSED);
        reservedSupply.setQuantityReserved(new BigDecimal("25.000"));
        reservedSupply = supplyRepository.save(reservedSupply);

        mockMvc.perform(put("/api/farmer/supply-portal/" + reservedSupply.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmer.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"expectedPricePerUnit\":99.00}"))
                .andExpect(status().isConflict());

        mockMvc.perform(patch("/api/admin/supply/" + reservedSupply.getId() + "/moderate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"REJECTED\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void concurrentOfferAcceptanceCreatesSingleOrderAndReservesStockOnce() throws Exception {
        FarmerActor farmer = createFarmerActor("MVP1 Concurrent Farmer");
        BuyerActor buyer = createBuyerActor("MVP1 Concurrent Buyer");
        Product crop = createProduct("Soybean-" + System.nanoTime(), "Pulses");

        SupplyListing supply = createSupply(farmer.farmer(), crop, SupplyStatus.AVAILABLE,
                new BigDecimal("100.000"), QuantityUnit.KG, "45.00",
                SupplyEvidenceStatus.EVIDENCE_ACCEPTED, InspectionStatus.PASSED);

        MvcResult offerRes = mockMvc.perform(post("/api/buyer/stage7/offers")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyer.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "supplyListingId": %d,
                                  "offeredQuantity": 40,
                                  "unit": "KG",
                                  "offeredPricePerUnit": 44,
                                  "message": "Concurrent accept race test"
                                }
                                """.formatted(supply.getId())))
                .andExpect(status().isCreated())
                .andReturn();
        long offerId = objectMapper.readTree(offerRes.getResponse().getContentAsString()).get("offerId").asLong();

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        List<Future<Integer>> futures = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            futures.add(pool.submit(() -> {
                ready.countDown();
                start.await(5, TimeUnit.SECONDS);
                return mockMvc.perform(post("/api/farmer/stage7/offers/" + offerId + "/accept")
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmer.token())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"note\":\"Accepting\"}"))
                        .andReturn()
                        .getResponse()
                        .getStatus();
            }));
        }
        assertTrue(ready.await(5, TimeUnit.SECONDS));
        start.countDown();

        int okCount = 0;
        for (Future<Integer> f : futures) {
            int status = f.get(15, TimeUnit.SECONDS);
            if (status == 200) okCount++;
        }
        pool.shutdown();

        assertEquals(1, okCount, "Exactly one concurrent accept should win");
        BuyerOffer lockedOffer = offerRepository.findById(offerId).orElseThrow();
        assertNotNull(lockedOffer.getCreatedOrderId());
        assertEquals(OfferStatus.CONVERTED_TO_ORDER, lockedOffer.getStatus());

        List<Order> createdOrders = orderRepository.findByBuyerId(buyer.buyer().getId()).stream()
                .filter(o -> Long.valueOf(offerId).equals(o.getSourceOfferId()))
                .toList();
        assertEquals(1, createdOrders.size(), "At most one order may be created per offer");

        SupplyListing reloadedSupply = supplyRepository.findById(supply.getId()).orElseThrow();
        assertEquals(0, reloadedSupply.getQuantityReserved().compareTo(new BigDecimal("40.000")));
        assertEquals(SupplyStatus.PARTIALLY_ALLOCATED, reloadedSupply.getStatus());
    }

    @Test
    void unitPrecisionGuardAndRequirementExpiryAreEnforced() throws Exception {
        FarmerActor farmer = createFarmerActor("MVP1 Unit Farmer");
        BuyerActor buyer = createBuyerActor("MVP1 Unit Buyer");
        Product crop = createProduct("Wheat-Unit-" + System.nanoTime(), "Grains");

        // 1. Sub-precision cross-unit offer (0.4 KG on TON supply -> rounds to 0.000 TON) is rejected cleanly
        SupplyListing tonSupply = createSupply(farmer.farmer(), crop, SupplyStatus.AVAILABLE,
                new BigDecimal("5.000"), QuantityUnit.TON, "25000.00",
                SupplyEvidenceStatus.EVIDENCE_ACCEPTED, InspectionStatus.PASSED);

        mockMvc.perform(post("/api/buyer/stage7/offers")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyer.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "supplyListingId": %d,
                                  "offeredQuantity": 0.4,
                                  "unit": "KG",
                                  "offeredPricePerUnit": 25
                                }
                                """.formatted(tonSupply.getId())))
                .andExpect(status().isBadRequest());

        authenticate(buyer.user().getId(), buyer.role().getId(), UserRole.BUYER);
        try {
            assertThrows(IllegalArgumentException.class, () ->
                    supplyReservationService.reserveSupply(tonSupply.getId(), new BigDecimal("0.4"), QuantityUnit.KG));
        } finally {
            SecurityContextHolder.clearContext();
        }
        assertEquals(0, supplyRepository.findById(tonSupply.getId()).orElseThrow().getQuantityReserved().compareTo(BigDecimal.ZERO));

        // 2. Compatible offer (250 KG on 10 QUINTAL supply) reports supplyRemainingQuantity in KG (1000 KG)
        SupplyListing quintalSupply = createSupply(farmer.farmer(), crop, SupplyStatus.AVAILABLE,
                new BigDecimal("10.000"), QuantityUnit.QUINTAL, "2500.00",
                SupplyEvidenceStatus.EVIDENCE_ACCEPTED, InspectionStatus.PASSED);

        MvcResult kgOfferRes = mockMvc.perform(post("/api/buyer/stage7/offers")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyer.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "supplyListingId": %d,
                                  "offeredQuantity": 250,
                                  "unit": "KG",
                                  "offeredPricePerUnit": 25
                                }
                                """.formatted(quintalSupply.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.supplyRemainingQuantity").value(1000.0))
                .andReturn();
        assertNotNull(objectMapper.readTree(kgOfferRes.getResponse().getContentAsString()).get("offerId"));

        // 3. Expired requirements are hidden from public open requirements & blocked for offers
        BuyerRequirement expiredReq = new BuyerRequirement();
        expiredReq.setBuyer(buyer.buyer());
        expiredReq.setProduct(crop);
        expiredReq.setRequestedQuantity(new BigDecimal("100.000"));
        expiredReq.setUnit(QuantityUnit.KG);
        expiredReq.setMinQuality(QualityGrade.A);
        expiredReq.setRequiredBy(LocalDate.now().minusDays(1));
        expiredReq.setExpiresAt(LocalDate.now().minusDays(1));
        expiredReq.setStatus(RequirementStatus.OPEN);
        expiredReq = requirementRepository.save(expiredReq);
        long expiredReqId = expiredReq.getId();

        mockMvc.perform(get("/api/marketplace/requirements")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmer.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == " + expiredReqId + ")]", hasSize(0)));

        mockMvc.perform(post("/api/farmer/stage7/offers")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmer.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "requirementId": %d,
                                  "supplyListingId": %d,
                                  "offeredQuantity": 1,
                                  "unit": "TON",
                                  "offeredPricePerUnit": 24000
                                }
                                """.formatted(expiredReqId, tonSupply.getId())))
                .andExpect(status().isConflict());
    }

    private void authenticate(Long userId, Long roleAccountId, UserRole role) {
        java.util.Set<String> authorities = authorityResolver.resolveAuthorities(role.name());
        java.util.List<org.springframework.security.core.authority.SimpleGrantedAuthority> granted = new ArrayList<>();
        granted.add(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_" + role.name()));
        for (String auth : authorities) {
            granted.add(new org.springframework.security.core.authority.SimpleGrantedAuthority(auth));
        }
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        new com.kisannexus.security.AuthenticatedPrincipal(
                                userId, roleAccountId, role.name(),
                                com.kisannexus.security.JwtTokenType.ACCESS,
                                authorities,
                                0L),
                        null,
                        granted
                )
        );
    }

    private Product createProduct(String name, String category) {
        Product p = new Product();
        p.setName(name);
        p.setCategory(category);
        p.setBaseUnit(QuantityUnit.KG);
        p.setActive(true);
        return productRepository.save(p);
    }

    private SupplyListing createSupply(
            Farmer farmer,
            Product product,
            SupplyStatus status,
            BigDecimal qty,
            QuantityUnit unit,
            String price,
            SupplyEvidenceStatus evidenceStatus,
            InspectionStatus inspectionStatus
    ) {
        SupplyListing s = new SupplyListing();
        s.setFarmer(farmer);
        s.setProduct(product);
        s.setQuantityAvailable(qty);
        s.setQuantityReserved(BigDecimal.ZERO);
        s.setUnit(unit);
        s.setExpectedPricePerUnit(new BigDecimal(price));
        s.setCurrency("INR");
        s.setQuality(QualityGrade.A);
        s.setLocation("Pune, MH");
        s.setAvailableFrom(LocalDate.now());
        s.setAvailableUntil(LocalDate.now().plusDays(15));
        s.setStatus(status);
        s.setVerificationStatus(evidenceStatus);
        s.setInspectionStatus(inspectionStatus);
        if (evidenceStatus == SupplyEvidenceStatus.EVIDENCE_ACCEPTED) {
            s.setVerifiedAt(Instant.now());
        }
        return supplyRepository.save(s);
    }

    private FarmerActor createFarmerActor(String name) {
        long seq = SEQ.incrementAndGet();
        User u = new User();
        u.setFullName(name);
        u.setMobileNumber("+" + seq);
        u.setEmail("farmer." + UUID.randomUUID() + "@example.com");
        u.setPasswordHash(passwordEncoder.encode("StrongPass123!"));
        u.setMobileVerified(true);
        u.setEmailVerified(true);
        u.setIdentityStatus(IdentityStatus.ACTIVE);
        u = userRepository.save(u);

        RoleAccount ra = new RoleAccount();
        ra.setUser(u);
        ra.setRole(UserRole.FARMER);
        ra.setRoleStatus(RoleStatus.ACTIVE);
        ra.setEmail(u.getEmail());
        ra.setEmailVerified(true);
        ra = roleAccountRepository.save(ra);

        Farmer f = new Farmer();
        f.setRoleAccount(ra);
        f.setFarmLocation("Pune, MH");
        f.setDistrict("Pune");
        f.setState("Maharashtra");
        f.setVerificationStatus(VerificationStatus.VERIFIED);
        f = farmerRepository.save(f);

        String tok = jwtService.generateAccessToken(u.getId(), ra.getId(), UserRole.FARMER.name(), u.getTokenVersion(),
                authorityResolver.resolveAuthorities(UserRole.FARMER.name()));
        return new FarmerActor(u, ra, f, tok);
    }

    private BuyerActor createBuyerActor(String name) {
        long seq = SEQ.incrementAndGet();
        User u = new User();
        u.setFullName(name);
        u.setMobileNumber("+" + seq);
        u.setEmail("buyer." + UUID.randomUUID() + "@example.com");
        u.setPasswordHash(passwordEncoder.encode("StrongPass123!"));
        u.setMobileVerified(true);
        u.setEmailVerified(true);
        u.setIdentityStatus(IdentityStatus.ACTIVE);
        u = userRepository.save(u);

        RoleAccount ra = new RoleAccount();
        ra.setUser(u);
        ra.setRole(UserRole.BUYER);
        ra.setRoleStatus(RoleStatus.ACTIVE);
        ra.setEmail(u.getEmail());
        ra.setEmailVerified(true);
        ra = roleAccountRepository.save(ra);

        Buyer b = new Buyer();
        b.setRoleAccount(ra);
        b.setName(name);
        b.setOrganizationName(name);
        b.setBuyerType(BuyerType.WHOLESALE);
        b.setRegisteredLocation("Mumbai, MH");
        b.setDeliveryLocation("Mumbai Yard");
        b.setVerificationStatus(VerificationStatus.VERIFIED);
        b.setProfilePublic(true);
        b = buyerRepository.save(b);

        String tok = jwtService.generateAccessToken(u.getId(), ra.getId(), UserRole.BUYER.name(), u.getTokenVersion(),
                authorityResolver.resolveAuthorities(UserRole.BUYER.name()));
        return new BuyerActor(u, ra, b, tok);
    }

    private AdminActor createAdminActor(String name) {
        long seq = SEQ.incrementAndGet();
        User u = new User();
        u.setFullName(name);
        u.setMobileNumber("+" + seq);
        u.setEmail("admin." + UUID.randomUUID() + "@example.com");
        u.setPasswordHash(passwordEncoder.encode("StrongPass123!"));
        u.setMobileVerified(true);
        u.setEmailVerified(true);
        u.setIdentityStatus(IdentityStatus.ACTIVE);
        u = userRepository.save(u);

        RoleAccount ra = new RoleAccount();
        ra.setUser(u);
        ra.setRole(UserRole.ADMIN);
        ra.setRoleStatus(RoleStatus.ACTIVE);
        ra.setEmail(u.getEmail());
        ra.setEmailVerified(true);
        ra = roleAccountRepository.save(ra);

        String tok = jwtService.generateAccessToken(u.getId(), ra.getId(), UserRole.ADMIN.name(), u.getTokenVersion(),
                authorityResolver.resolveAuthorities(UserRole.ADMIN.name()));
        return new AdminActor(u, ra, tok);
    }

    private record FarmerActor(User user, RoleAccount role, Farmer farmer, String token) {}
    private record BuyerActor(User user, RoleAccount role, Buyer buyer, String token) {}
    private record AdminActor(User user, RoleAccount role, String token) {}
}
