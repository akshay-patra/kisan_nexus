package com.kisannexus.authorization;

import com.kisannexus.audit.AuditLogRepository;
import com.kisannexus.authentication.RefreshTokenRepository;
import com.kisannexus.authentication.RefreshTokenService;
import com.kisannexus.buyers.Buyer;
import com.kisannexus.buyers.BuyerRepository;
import com.kisannexus.common.enums.*;
import com.kisannexus.farmers.Farmer;
import com.kisannexus.farmers.FarmerRepository;
import com.kisannexus.fpos.Fpo;
import com.kisannexus.fpos.FpoMember;
import com.kisannexus.fpos.FpoMemberRepository;
import com.kisannexus.fpos.FpoRepository;
import com.kisannexus.products.Product;
import com.kisannexus.products.ProductRepository;
import com.kisannexus.requirements.BuyerRequirement;
import com.kisannexus.requirements.RequirementRepository;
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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class RbacAndOwnershipIntegrationTest {

    private static final AtomicLong MOBILE_SEQ = new AtomicLong(9600000000L);

    @Autowired private WebApplicationContext context;
    @Autowired private UserRepository userRepository;
    @Autowired private RoleAccountRepository roleAccountRepository;
    @Autowired private FarmerRepository farmerRepository;
    @Autowired private BuyerRepository buyerRepository;
    @Autowired private FpoRepository fpoRepository;
    @Autowired private FpoMemberRepository fpoMemberRepository;
    @Autowired private ProductRepository productRepository;
    @Autowired private SupplyRepository supplyRepository;
    @Autowired private RequirementRepository requirementRepository;
    @Autowired private RefreshTokenService refreshTokenService;
    @Autowired private RefreshTokenRepository refreshTokenRepository;
    @Autowired private AuditLogRepository auditLogRepository;
    @Autowired private RolePermissionRegistry permissionRegistry;
    @Autowired private JwtService jwtService;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private ObjectMapper objectMapper;

    private MockMvc mockMvc;
    private Product product;

    @BeforeEach
    void setup() {
        this.mockMvc = MockMvcBuilders
                .webAppContextSetup(this.context)
                .apply(springSecurity())
                .build();

        product = new Product();
        product.setName("RBAC Wheat " + System.nanoTime());
        product.setCategory("Grains");
        product.setBaseUnit(QuantityUnit.KG);
        product = productRepository.saveAndFlush(product);
    }

    private User createUser(String name) {
        long n = MOBILE_SEQ.incrementAndGet();
        User u = new User();
        u.setFullName(name);
        u.setMobileNumber("+91" + n);
        u.setEmail((name.replaceAll("\\s+", ".").toLowerCase() + "." + n + "@example.com"));
        u.setEmailVerified(true);
        u.setMobileVerified(false);
        u.setPasswordHash(passwordEncoder.encode("Pass@1234"));
        u.setIdentityStatus(IdentityStatus.ACTIVE);
        return userRepository.saveAndFlush(u);
    }

    private RoleAccount createRoleAccount(User u, UserRole role) {
        RoleAccount ra = new RoleAccount();
        ra.setUser(u);
        ra.setRole(role);
        ra.setEmailVerified(true);
        ra.setRoleStatus(RoleStatus.ACTIVE);
        return roleAccountRepository.saveAndFlush(ra);
    }

    private Farmer createFarmerProfile(RoleAccount ra, String location) {
        Farmer f = new Farmer();
        f.setRoleAccount(ra);
        f.setFarmLocation(location);
        return farmerRepository.saveAndFlush(f);
    }

    private Buyer createBuyerProfile(RoleAccount ra, String name) {
        Buyer b = new Buyer();
        b.setRoleAccount(ra);
        b.setName(name);
        b.setBuyerType(BuyerType.WHOLESALE);
        b.setDeliveryLocation("APMC Market " + name);
        b.setBillingAddress("Secret Billing Address " + name);
        return buyerRepository.saveAndFlush(b);
    }

    private Fpo createFpoWithMember(RoleAccount ra, String fpoName, FpoMembershipRole memRole) {
        Fpo fpo = new Fpo();
        fpo.setFpoName(fpoName);
        fpo.setLocation("Nashik");
        fpo = fpoRepository.saveAndFlush(fpo);

        FpoMember member = new FpoMember();
        member.setFpo(fpo);
        member.setRoleAccount(ra);
        member.setMembershipRole(memRole);
        member.setMembershipStatus(MembershipStatus.ACTIVE);
        fpoMemberRepository.saveAndFlush(member);
        return fpo;
    }

    private String accessToken(User u, RoleAccount ra) {
        return jwtService.generateAccessToken(
                u.getId(),
                ra.getId(),
                ra.getRole().name(),
                permissionRegistry.resolveAuthorities(ra.getRole().name())
        );
    }

    // -------------------------------------------------------------------------
    // A. Principal, URL Security & Token Forgery Isolation
    // -------------------------------------------------------------------------

    @Test
    void principalIgnoresForgedJwtAdminAuthoritiesAndBlocksPreAuthAndMissingAuth() throws Exception {
        User farmerUser = createUser("Farmer One");
        RoleAccount farmerRole = createRoleAccount(farmerUser, UserRole.FARMER);
        createFarmerProfile(farmerRole, "Pune");

        // Even if an ACCESS token carries spoofed ADMIN strings, filter re-derives server authorities from DB role
        String spoofedClaimsToken = jwtService.generateAccessToken(
                farmerUser.getId(),
                farmerRole.getId(),
                "FARMER",
                List.of("ROLE_ADMIN", "admin:users:manage", "*")
        );

        mockMvc.perform(get("/api/admin/dashboard")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + spoofedClaimsToken))
                .andExpect(status().isForbidden());

        // PRE_AUTH token cannot access business APIs
        String preAuth = jwtService.generatePreAuthToken(farmerUser.getId());
        mockMvc.perform(get("/api/farmer/supply")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + preAuth))
                .andExpect(status().isUnauthorized());

        // Missing auth -> 401 on protected and unknown routes (never accidentally public)
        mockMvc.perform(get("/api/farmer/supply")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/unknown/internal/debug")).andExpect(status().isUnauthorized());
    }

    // -------------------------------------------------------------------------
    // B. Farmer Supply & Buyer Requirement Role + Ownership + IDOR Enforcement
    // -------------------------------------------------------------------------

    @Test
    void farmerSupplyIsolationAndBuyerRequirementIsolationPreventIdorAndCrossRoleAccess() throws Exception {
        User userFA = createUser("Farmer A");
        RoleAccount raFA = createRoleAccount(userFA, UserRole.FARMER);
        Farmer farmerA = createFarmerProfile(raFA, "District A");
        String tokenFA = accessToken(userFA, raFA);

        User userFB = createUser("Farmer B");
        RoleAccount raFB = createRoleAccount(userFB, UserRole.FARMER);
        Farmer farmerB = createFarmerProfile(raFB, "District B");
        String tokenFB = accessToken(userFB, raFB);

        User userBA = createUser("Buyer A");
        RoleAccount raBA = createRoleAccount(userBA, UserRole.BUYER);
        createBuyerProfile(raBA, "BuyerCorpA");
        String tokenBA = accessToken(userBA, raBA);

        User userBB = createUser("Buyer B");
        RoleAccount raBB = createRoleAccount(userBB, UserRole.BUYER);
        createBuyerProfile(raBB, "BuyerCorpB");
        String tokenBB = accessToken(userBB, raBB);

        // Farmer A creates supply listing (client cannot inject farmerB's ID)
        MvcResult createSupplyRes = mockMvc.perform(post("/api/farmer/supply")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenFA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "farmerId": %d,
                                    "productId": %d,
                                    "quantityAvailable": 100.000,
                                    "unit": "KG",
                                    "expectedPricePerUnit": 40.00,
                                    "quality": "A",
                                    "location": "Village A"
                                }
                                """.formatted(farmerB.getId(), product.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.farmerId").value(farmerA.getId()))
                .andReturn();
        Long listingIdA = objectMapper.readTree(createSupplyRes.getResponse().getContentAsString()).get("id").asLong();

        // Farmer B cannot read, update, or delete Farmer A's listing
        mockMvc.perform(get("/api/farmer/supply/" + listingIdA)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenFB))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/farmer/supply/" + listingIdA)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenFB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"expectedPricePerUnit\": 10.00}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/farmer/supply/" + listingIdA)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenFB))
                .andExpect(status().isForbidden());

        // Farmer B listMine returns empty (DB-scoped)
        mockMvc.perform(get("/api/farmer/supply")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenFB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        // Buyer cannot create, update, or delete farmer supply listings
        mockMvc.perform(post("/api/farmer/supply")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenBA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"productId": %d, "quantityAvailable": 10, "unit": "KG", "expectedPricePerUnit": 20, "quality": "A"}
                                """.formatted(product.getId())))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/farmer/supply/" + listingIdA)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenBA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"expectedPricePerUnit\": 5.00}"))
                .andExpect(status().isForbidden());

        // Unverified supply created via legacy /api/farmer/supply stays hidden from marketplace until verified
        mockMvc.perform(get("/api/marketplace/supply")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenBA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == " + listingIdA + ")]", hasSize(0)));

        SupplyListing createdListingA = supplyRepository.findById(listingIdA).orElseThrow();
        createdListingA.setStatus(SupplyStatus.AVAILABLE);
        createdListingA.setVerificationStatus(SupplyEvidenceStatus.EVIDENCE_ACCEPTED);
        createdListingA.setVerifiedAt(java.time.Instant.now());
        supplyRepository.saveAndFlush(createdListingA);

        MvcResult marketplaceRes = mockMvc.perform(get("/api/marketplace/supply")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenBA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == " + listingIdA + ")]", hasSize(1)))
                .andReturn();
        var marketplaceNode = objectMapper.readTree(marketplaceRes.getResponse().getContentAsString());
        var listingNode = java.util.stream.StreamSupport.stream(marketplaceNode.spliterator(), false)
                .filter(node -> node.get("id").asLong() == listingIdA)
                .findFirst()
                .orElseThrow();
        assertFalse(listingNode.has("mobileNumber"));
        assertFalse(listingNode.has("email"));
        assertFalse(listingNode.has("farmerId"));

        // Buyer A creates requirement; Farmer cannot; Buyer B cannot read/update/delete it
        MvcResult createReqRes = mockMvc.perform(post("/api/buyer/requirements")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenBA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "productId": %d,
                                    "requestedQuantity": 50.000,
                                    "unit": "KG",
                                    "targetPricePerUnit": 38.00,
                                    "minQuality": "A",
                                    "requiredBy": "%s"
                                }
                                """.formatted(product.getId(), LocalDate.now().plusDays(7))))
                .andExpect(status().isCreated())
                .andReturn();
        Long reqIdA = objectMapper.readTree(createReqRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/buyer/requirements")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenFA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"productId": %d, "requestedQuantity": 10, "unit": "KG", "minQuality": "A", "requiredBy": "%s"}
                                """.formatted(product.getId(), LocalDate.now().plusDays(3))))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/buyer/requirements/" + reqIdA)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenBB))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/buyer/requirements/" + reqIdA)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenBB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetPricePerUnit\": 1.00}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/buyer/requirements/" + reqIdA)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenBB))
                .andExpect(status().isForbidden());

        // Own CRUD succeeds
        mockMvc.perform(delete("/api/farmer/supply/" + listingIdA)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenFA))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/buyer/requirements/" + reqIdA)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenBA))
                .andExpect(status().isNoContent());
    }

    // -------------------------------------------------------------------------
    // C. Order Visibility, Item-Level Scoping & Role Transition Security
    // -------------------------------------------------------------------------

    @Test
    void ordersEnforceParticipantItemScopingAndStateTransitionMatrix() throws Exception {
        User uFA = createUser("Order Farmer A");
        RoleAccount raFA = createRoleAccount(uFA, UserRole.FARMER);
        Farmer fA = createFarmerProfile(raFA, "Nashik");
        String tokFA = accessToken(uFA, raFA);

        User uFB = createUser("Order Farmer B");
        RoleAccount raFB = createRoleAccount(uFB, UserRole.FARMER);
        Farmer fB = createFarmerProfile(raFB, "Satara");
        String tokFB = accessToken(uFB, raFB);

        User uFC = createUser("Unrelated Farmer C");
        RoleAccount raFC = createRoleAccount(uFC, UserRole.FARMER);
        createFarmerProfile(raFC, "Nagpur");
        String tokFC = accessToken(uFC, raFC);

        User uBA = createUser("Order Buyer A");
        RoleAccount raBA = createRoleAccount(uBA, UserRole.BUYER);
        createBuyerProfile(raBA, "AlphaBuyer");
        String tokBA = accessToken(uBA, raBA);

        User uBB = createUser("Order Buyer B");
        RoleAccount raBB = createRoleAccount(uBB, UserRole.BUYER);
        Buyer buyerB = createBuyerProfile(raBB, "BetaBuyer");
        String tokBB = accessToken(uBB, raBB);

        SupplyListing listA = new SupplyListing();
        listA.setFarmer(fA);
        listA.setProduct(product);
        listA.setQuantityAvailable(new BigDecimal("100.000"));
        listA.setQuantityReserved(BigDecimal.ZERO);
        listA.setUnit(QuantityUnit.KG);
        listA.setExpectedPricePerUnit(new BigDecimal("30.00"));
        listA.setQuality(QualityGrade.A);
        listA.setAvailableFrom(LocalDate.now());
        listA.setVerificationStatus(SupplyEvidenceStatus.EVIDENCE_ACCEPTED);
        listA = supplyRepository.saveAndFlush(listA);

        SupplyListing listB = new SupplyListing();
        listB.setFarmer(fB);
        listB.setProduct(product);
        listB.setQuantityAvailable(new BigDecimal("100.000"));
        listB.setQuantityReserved(BigDecimal.ZERO);
        listB.setUnit(QuantityUnit.KG);
        listB.setExpectedPricePerUnit(new BigDecimal("35.00"));
        listB.setQuality(QualityGrade.A);
        listB.setAvailableFrom(LocalDate.now());
        listB.setVerificationStatus(SupplyEvidenceStatus.EVIDENCE_ACCEPTED);
        listB = supplyRepository.saveAndFlush(listB);

        // Buyer A places multi-farmer order (cannot attach Buyer B's requirement or ID)
        BuyerRequirement reqB = new BuyerRequirement();
        reqB.setBuyer(buyerB);
        reqB.setProduct(product);
        reqB.setRequestedQuantity(new BigDecimal("20.000"));
        reqB.setUnit(QuantityUnit.KG);
        reqB.setMinQuality(QualityGrade.A);
        reqB.setRequiredBy(LocalDate.now().plusDays(5));
        reqB = requirementRepository.saveAndFlush(reqB);

        mockMvc.perform(post("/api/orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokBA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "requirementId": %d,
                                    "deliveryAddressSnapshot": "Buyer A Warehouse",
                                    "lines": [{"supplyListingId": %d, "quantity": 10, "unit": "KG"}]
                                }
                                """.formatted(reqB.getId(), listA.getId())))
                .andExpect(status().isForbidden());

        MvcResult orderRes = mockMvc.perform(post("/api/orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokBA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "deliveryAddressSnapshot": "Secret Buyer A Delivery Yard",
                                    "logisticsFee": 25.00,
                                    "lines": [
                                        {"supplyListingId": %d, "quantity": 10, "unit": "KG"},
                                        {"supplyListingId": %d, "quantity": 20, "unit": "KG"}
                                    ]
                                }
                                """.formatted(listA.getId(), listB.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.items", hasSize(2)))
                .andReturn();
        Long orderId = objectMapper.readTree(orderRes.getResponse().getContentAsString()).get("id").asLong();

        // Buyer B cannot read Buyer A's order -> 403
        mockMvc.perform(get("/api/orders/" + orderId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokBB))
                .andExpect(status().isForbidden());

        // Farmer C (unrelated) cannot access order -> 403
        mockMvc.perform(get("/api/orders/" + orderId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokFC))
                .andExpect(status().isForbidden());

        // Farmer A sees ONLY Farmer A's item (and private buyer address/ID redacted!)
        mockMvc.perform(get("/api/orders/" + orderId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokFA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.buyerId").value(nullValue()))
                .andExpect(jsonPath("$.deliveryAddressSnapshot").value(nullValue()))
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].supplyListingId").value(listA.getId()));

        // Buyer cannot dispatch order -> 403
        mockMvc.perform(patch("/api/orders/" + orderId + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokBA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nextStatus\": \"DISPATCHED\", \"note\": \"Spoof dispatch\"}"))
                .andExpect(status().isForbidden());

        // Fulfilling Farmer A confirms -> Farmer A cannot cancel? Check transition restrictions; Buyer CAN cancel PENDING, let's test Farmer CONFIRMED -> DISPATCHED
        mockMvc.perform(patch("/api/orders/" + orderId + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokFA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nextStatus\": \"CONFIRMED\", \"note\": \"Confirmed\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"));

        // Invalid transition CONFIRMED -> DELIVERED skipped -> 409 Conflict
        mockMvc.perform(patch("/api/orders/" + orderId + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokFB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nextStatus\": \"DELIVERED\"}"))
                .andExpect(status().isConflict());
    }

    // -------------------------------------------------------------------------
    // D. FPO Membership & Admin Operations + Immediate Account Suspension
    // -------------------------------------------------------------------------

    @Test
    void fpoMembershipAdminOperationsAndRoleSwitchingEnforceStrictBoundaries() throws Exception {
        User uFpoAdmin = createUser("FPO Admin");
        RoleAccount raFpoAdmin = createRoleAccount(uFpoAdmin, UserRole.FPO);
        Fpo fpo1 = createFpoWithMember(raFpoAdmin, "FPO Alpha", FpoMembershipRole.ADMIN);
        String tokFpoAdmin = accessToken(uFpoAdmin, raFpoAdmin);

        User uFpoMember = createUser("FPO Regular Member");
        RoleAccount raFpoMember = createRoleAccount(uFpoMember, UserRole.FPO);
        FpoMember regularMem = new FpoMember();
        regularMem.setFpo(fpo1);
        regularMem.setRoleAccount(raFpoMember);
        regularMem.setMembershipRole(FpoMembershipRole.MEMBER);
        regularMem.setMembershipStatus(MembershipStatus.ACTIVE);
        fpoMemberRepository.saveAndFlush(regularMem);
        String tokFpoMember = accessToken(uFpoMember, raFpoMember);

        User uOutsiderFpo = createUser("FPO Outsider");
        RoleAccount raOutsiderFpo = createRoleAccount(uOutsiderFpo, UserRole.FPO);
        createFpoWithMember(raOutsiderFpo, "FPO Beta", FpoMembershipRole.ADMIN);
        String tokOutsiderFpo = accessToken(uOutsiderFpo, raOutsiderFpo);

        // Outsider FPO cannot read/update FPO Alpha or create aggregations
        mockMvc.perform(get("/api/fpo/" + fpo1.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokOutsiderFpo))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/fpo/" + fpo1.getId() + "/aggregations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokOutsiderFpo)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"productId": %d, "targetQuantity": 100, "unit": "KG", "location": "Hub", "aggregationDate": "%s"}
                                """.formatted(product.getId(), LocalDate.now().plusDays(2))))
                .andExpect(status().isForbidden());

        // Regular FPO MEMBER can read FPO profile, CANNOT update FPO profile or create aggregation
        mockMvc.perform(get("/api/fpo/" + fpo1.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokFpoMember))
                .andExpect(status().isOk());
        mockMvc.perform(put("/api/fpo/" + fpo1.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokFpoMember)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"location\": \"Hacked Hub\"}"))
                .andExpect(status().isForbidden());

        // FPO ADMIN can create aggregation
        mockMvc.perform(post("/api/fpo/" + fpo1.getId() + "/aggregations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokFpoAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"productId": %d, "targetQuantity": 200, "unit": "KG", "location": "Alpha Hub", "aggregationDate": "%s"}
                                """.formatted(product.getId(), LocalDate.now().plusDays(2))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.fpoId").value(fpo1.getId()));

        // Multi-role user switching roles & refresh token isolation
        User multiUser = createUser("Multi Role User");
        RoleAccount multiFarmerRole = createRoleAccount(multiUser, UserRole.FARMER);
        RoleAccount multiBuyerRole = createRoleAccount(multiUser, UserRole.BUYER);
        createFarmerProfile(multiFarmerRole, "MultiFarm");
        createBuyerProfile(multiBuyerRole, "MultiBuyer");

        String farmerTok = accessToken(multiUser, multiFarmerRole);
        // FARMER session cannot access BUYER endpoints -> 403
        mockMvc.perform(get("/api/buyer/profile")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerTok))
                .andExpect(status().isForbidden());

        // Refreshing FARMER session keeps role=FARMER
        var farmerRefresh = refreshTokenService.issueSessionToken(multiUser, multiFarmerRole);
        mockMvc.perform(post("/api/auth/refresh")
                        .header("Origin", "http://localhost:3000")
                        .header("X-Requested-With", "XMLHttpRequest")
                        .cookie(new Cookie("KISAN_REFRESH_TOKEN", farmerRefresh.rawToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.selectedRole.roleAccountId").value(multiFarmerRole.getId()))
                .andExpect(jsonPath("$.selectedRole.role").value("FARMER"));

        // Non-admin cannot access /api/admin/** -> 403
        mockMvc.perform(get("/api/admin/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerTok))
                .andExpect(status().isForbidden());

        // ADMIN provisioned in DB accesses admin endpoints (passwordHash omitted) and suspends multiUser
        User adminUser = createUser("Platform Admin");
        RoleAccount adminRole = createRoleAccount(adminUser, UserRole.ADMIN);
        String adminTok = accessToken(adminUser, adminRole);

        long auditBefore = auditLogRepository.count();
        mockMvc.perform(get("/api/admin/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminTok))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].passwordHash").doesNotExist());

        mockMvc.perform(patch("/api/admin/users/" + multiUser.getId() + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminTok)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"SUSPENDED\", \"reason\": \"Policy violation\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.identityStatus").value("SUSPENDED"));

        assertTrue(auditLogRepository.count() > auditBefore);
        assertEquals(0, refreshTokenRepository.countByUserIdAndRevokedAtIsNull(multiUser.getId()));

        // Existing ACCESS JWT for suspended user is immediately rejected with 403
        mockMvc.perform(get("/api/farmer/profile")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerTok))
                .andExpect(status().isForbidden());
    }
}
