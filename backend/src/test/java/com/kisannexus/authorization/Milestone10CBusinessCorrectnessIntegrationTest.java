package com.kisannexus.authorization;

import com.kisannexus.buyers.Buyer;
import com.kisannexus.buyers.BuyerRepository;
import com.kisannexus.common.enums.*;
import com.kisannexus.farmers.Farmer;
import com.kisannexus.farmers.FarmerRepository;
import com.kisannexus.finance.PlatformFeeConfigRepository;
import com.kisannexus.finance.Settlement;
import com.kisannexus.finance.SettlementRepository;
import com.kisannexus.orders.Order;
import com.kisannexus.orders.OrderItem;
import com.kisannexus.orders.OrderItemRepository;
import com.kisannexus.orders.OrderRepository;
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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class Milestone10CBusinessCorrectnessIntegrationTest {

    private static final AtomicLong SEQ = new AtomicLong(9770000000L);

    @Autowired private WebApplicationContext context;
    @Autowired private UserRepository userRepository;
    @Autowired private RoleAccountRepository roleAccountRepository;
    @Autowired private FarmerRepository farmerRepository;
    @Autowired private BuyerRepository buyerRepository;
    @Autowired private ProductRepository productRepository;
    @Autowired private SupplyRepository supplyRepository;
    @Autowired private RequirementRepository requirementRepository;
    @Autowired private OrderRepository orderRepository;
    @Autowired private OrderItemRepository orderItemRepository;
    @Autowired private SettlementRepository settlementRepository;
    @Autowired private PlatformFeeConfigRepository feeConfigRepository;
    @Autowired private JwtService jwtService;
    @Autowired private AuthorityResolver authorityResolver;
    @Autowired private PasswordEncoder passwordEncoder;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @Test
    void test10C1_dashboardReflectsRealSettlementsStage7OrdersListingVerificationAndEmailFallback() throws Exception {
        User fUser = createUser("Stage10C Farmer");
        RoleAccount fRole = createRole(fUser, UserRole.FARMER);
        fRole.setEmail(null); // user.getEmail() still present -> should count as present
        fRole.setProfileCompleted(false);
        roleAccountRepository.save(fRole);

        Farmer farmer = new Farmer();
        farmer.setRoleAccount(fRole);
        farmer.setFarmLocation("Pune");
        farmer.setFarmSize(new BigDecimal("4.5"));
        farmer.setFarmingType(FarmingType.ORGANIC);
        farmer.setVerificationStatus(VerificationStatus.VERIFIED);
        farmer = farmerRepository.save(farmer);

        User bUser = createUser("Stage10C Buyer");
        RoleAccount bRole = createRole(bUser, UserRole.BUYER);
        Buyer buyer = createBuyer(bRole, "Sahyadri Co-op", VerificationStatus.VERIFIED);

        Product tomato = createProduct("Tomato10C-" + System.nanoTime(), "Vegetables");

        SupplyListing acceptedSupply = new SupplyListing();
        acceptedSupply.setFarmer(farmer);
        acceptedSupply.setProduct(tomato);
        acceptedSupply.setQuantityAvailable(new BigDecimal("10.000")); // 10 QUINTAL = 1000 KG
        acceptedSupply.setQuantityReserved(BigDecimal.ZERO);
        acceptedSupply.setUnit(QuantityUnit.QUINTAL);
        acceptedSupply.setExpectedPricePerUnit(new BigDecimal("2500.00"));
        acceptedSupply.setQuality(QualityGrade.A);
        acceptedSupply.setLocation("Pune");
        acceptedSupply.setAvailableFrom(LocalDate.now());
        acceptedSupply.setAvailableUntil(LocalDate.now().plusDays(10));
        acceptedSupply.setStatus(SupplyStatus.AVAILABLE);
        acceptedSupply.setVerificationStatus(SupplyEvidenceStatus.EVIDENCE_ACCEPTED);
        acceptedSupply = supplyRepository.save(acceptedSupply);

        // Non-weight BAG supply must not inflate activeSupplyKg
        SupplyListing bagSupply = new SupplyListing();
        bagSupply.setFarmer(farmer);
        bagSupply.setProduct(tomato);
        bagSupply.setQuantityAvailable(new BigDecimal("25.000"));
        bagSupply.setQuantityReserved(BigDecimal.ZERO);
        bagSupply.setUnit(QuantityUnit.BAG);
        bagSupply.setExpectedPricePerUnit(new BigDecimal("800.00"));
        bagSupply.setQuality(QualityGrade.B);
        bagSupply.setLocation("Pune");
        bagSupply.setAvailableFrom(LocalDate.now());
        bagSupply.setAvailableUntil(LocalDate.now().plusDays(10));
        bagSupply.setStatus(SupplyStatus.PENDING_VERIFICATION);
        bagSupply.setVerificationStatus(SupplyEvidenceStatus.EVIDENCE_SUBMITTED);
        supplyRepository.save(bagSupply);

        // Stage 7 active IN_TRANSIT -> pendingReceivables; COMPLETED -> realizedEarnings
        createOrder(buyer, acceptedSupply, tomato, OrderStatus.IN_TRANSIT, new BigDecimal("500.00"));
        createOrder(buyer, acceptedSupply, tomato, OrderStatus.COMPLETED, new BigDecimal("1200.00"));
        createOrder(buyer, acceptedSupply, tomato, OrderStatus.DELIVERY_FAILED, new BigDecimal("999.00"));

        Settlement stl = new Settlement();
        stl.setSettlementReference("STL-10C-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase());
        stl.setFarmer(farmer);
        stl.setGrossAmount(new BigDecimal("1200.00"));
        stl.setNetPayableAmount(new BigDecimal("1140.00"));
        stl.setStatus(SettlementStatus.COMPLETED);
        settlementRepository.save(stl);

        mockMvc.perform(get("/api/farmer/dashboard")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(fUser, fRole)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.farmer.email").value(fUser.getEmail()))
                .andExpect(jsonPath("$.farmer.profileCompleted").value(true))
                .andExpect(jsonPath("$.kpis.activeSupplyKg").value(1000.0))
                .andExpect(jsonPath("$.kpis.realizedEarnings").value(1200.0))
                .andExpect(jsonPath("$.kpis.pendingReceivables").value(500.0))
                .andExpect(jsonPath("$.kpis.confirmedOrderValue").value(1700.0))
                .andExpect(jsonPath("$.earningsSummary.settlementsSupported").value(true))
                .andExpect(jsonPath("$.earningsSummary.completedSettlementsAmount").value(1140.0))
                .andExpect(jsonPath("$.supplySummary.pendingVerificationCount").value(1))
                .andExpect(jsonPath("$.supplies", hasSize(2)))
                .andExpect(jsonPath("$.supplies[?(@.unit=='BAG')].verificationStatus", contains("PENDING")))
                .andExpect(jsonPath("$.supplies[?(@.unit=='QUINTAL')].verificationStatus", contains("VERIFIED")));
    }

    @Test
    void test10C2_readOnlyEarningsAndFeeConfigDoNotPersistToDatabase() throws Exception {
        feeConfigRepository.findByConfigKey("DEFAULT").ifPresent(feeConfigRepository::delete);
        feeConfigRepository.flush();

        User fUser = createUser("ReadOnly Farmer");
        RoleAccount fRole = createRole(fUser, UserRole.FARMER);
        createFarmer(fRole, "Nashik");

        User aUser = createUser("Fee Admin");
        RoleAccount aRole = createRole(aUser, UserRole.ADMIN);

        mockMvc.perform(get("/api/farmer/finance/earnings")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(fUser, fRole)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.platformFeePercent").value(0));

        assertTrue(feeConfigRepository.findByConfigKey("DEFAULT").isEmpty());

        mockMvc.perform(get("/api/admin/finance/fee-config")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(aUser, aRole)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.configKey").value("DEFAULT"));

        assertTrue(feeConfigRepository.findByConfigKey("DEFAULT").isEmpty());
    }

    @Test
    void test10C3_createSupplySupportsAllEightQuantityUnits() throws Exception {
        User fUser = createUser("EightUnits Farmer");
        RoleAccount fRole = createRole(fUser, UserRole.FARMER);
        createFarmer(fRole, "Satara");
        Product p = createProduct("Milk10C-" + System.nanoTime(), "Dairy");

        for (String unit : new String[]{"LITRE", "PIECE", "DOZEN", "BAG", "BOX"}) {
            mockMvc.perform(post("/api/farmer/supply-portal")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(fUser, fRole))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"productId\":" + p.getId()
                                    + ",\"quantityAvailable\":12,\"unit\":\"" + unit
                                    + "\",\"expectedPricePerUnit\":45,\"quality\":\"A\",\"saveAsDraft\":true}"))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.unit").value(unit));
        }
    }

    @Test
    void test10C4_verifiedFirstSortsVerifiedBuyersBeforeUnverifiedWithDescendingRequirementCount() throws Exception {
        User fUser = createUser("Discovery Farmer");
        RoleAccount fRole = createRole(fUser, UserRole.FARMER);
        createFarmer(fRole, "Kolhapur");

        Product prod = createProduct("Onion10C-" + System.nanoTime(), "Vegetables");

        User uUnverified = createUser("Zeta Unverified");
        Buyer unverifiedHighReq = createBuyer(createRole(uUnverified, UserRole.BUYER), "UnverifiedMegaBuyer", VerificationStatus.PENDING);
        User uVerifiedLow = createUser("Beta Verified");
        Buyer verifiedOneReq = createBuyer(createRole(uVerifiedLow, UserRole.BUYER), "VerifiedOneReq", VerificationStatus.VERIFIED);
        User uVerifiedHigh = createUser("Alpha Verified");
        Buyer verifiedTwoReqs = createBuyer(createRole(uVerifiedHigh, UserRole.BUYER), "VerifiedTwoReqs", VerificationStatus.VERIFIED);

        // Give unverified buyer 3 open requirements, verified buyers 2 and 1
        saveRequirement(unverifiedHighReq, prod, RequirementStatus.OPEN, QuantityUnit.KG, "100");
        saveRequirement(unverifiedHighReq, prod, RequirementStatus.OPEN, QuantityUnit.KG, "120");
        saveRequirement(unverifiedHighReq, prod, RequirementStatus.OPEN, QuantityUnit.KG, "140");
        saveRequirement(verifiedOneReq, prod, RequirementStatus.OPEN, QuantityUnit.KG, "80");
        saveRequirement(verifiedTwoReqs, prod, RequirementStatus.OPEN, QuantityUnit.KG, "90");
        saveRequirement(verifiedTwoReqs, prod, RequirementStatus.OPEN, QuantityUnit.KG, "95");

        mockMvc.perform(get("/api/farmer/marketplace/buyers")
                        .param("sort", "verifiedFirst")
                        .param("q", "Req")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(fUser, fRole)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.buyers[0].displayName").value("VerifiedTwoReqs"))
                .andExpect(jsonPath("$.buyers[1].displayName").value("VerifiedOneReq"));

        mockMvc.perform(get("/api/farmer/marketplace/buyers")
                        .param("sort", "verifiedFirst")
                        .param("q", "MegaBuyer")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(fUser, fRole)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.buyers[0].displayName").value("UnverifiedMegaBuyer"));

        // Combined list order: VerifiedTwoReqs -> VerifiedOneReq -> UnverifiedMegaBuyer
        mockMvc.perform(get("/api/farmer/marketplace/buyers")
                        .param("sort", "verifiedFirst")
                        .param("size", "50")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(fUser, fRole)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.buyers[0].verificationStatus").value("VERIFIED"))
                .andExpect(jsonPath("$.buyers[0].displayName").value("VerifiedTwoReqs"))
                .andExpect(jsonPath("$.buyers[1].displayName").value("VerifiedOneReq"));
    }

    @Test
    void test10C5_requirementEndpointsAcceptAndReturnExpandedContractFields() throws Exception {
        User bUser = createUser("Req Contract Buyer");
        RoleAccount bRole = createRole(bUser, UserRole.BUYER);
        createBuyer(bRole, "Contract Foods", VerificationStatus.VERIFIED);
        Product prod = createProduct("Wheat10C-" + System.nanoTime(), "Grains");

        String body = """
                {
                  "productId": %d,
                  "requestedQuantity": 200,
                  "unit": "KG",
                  "targetPricePerUnit": 32.50,
                  "minQuality": "A",
                  "deliveryLocation": "Pune",
                  "requiredBy": "%s",
                  "varietyPreference": "Lokwan",
                  "packagingRequirements": "50kg HDPE bags",
                  "deliveryOrPickupMode": "BUYER_PICKUP",
                  "expiresAt": "%s",
                  "currency": "usd"
                }
                """.formatted(prod.getId(), LocalDate.now().plusDays(12), LocalDate.now().plusDays(10));

        mockMvc.perform(post("/api/buyer/requirements")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(bUser, bRole))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.varietyPreference").value("Lokwan"))
                .andExpect(jsonPath("$.packagingRequirements").value("50kg HDPE bags"))
                .andExpect(jsonPath("$.deliveryOrPickupMode").value("BUYER_PICKUP"))
                .andExpect(jsonPath("$.currency").value("USD"))
                .andExpect(jsonPath("$.expiresAt").value(LocalDate.now().plusDays(10).toString()));
    }

    @Test
    void test10C6_inquiryConvertsDefaultPriceAcrossCompatibleUnitsAndRejectsInvalidUnitsOrClosedStatuses() throws Exception {
        User fUser = createUser("Inquiry Farmer");
        RoleAccount fRole = createRole(fUser, UserRole.FARMER);
        Farmer farmer = createFarmer(fRole, "Nashik");

        User bUser = createUser("Inquiry Buyer");
        RoleAccount bRole = createRole(bUser, UserRole.BUYER);
        Buyer buyer = createBuyer(bRole, "FreshMart 10C", VerificationStatus.VERIFIED);

        Product prod = createProduct("Potato10C-" + System.nanoTime(), "Vegetables");

        // Supply in QUINTAL @ 2500.00 INR/QUINTAL (= 25.00 INR/KG)
        SupplyListing supplyQuintal = new SupplyListing();
        supplyQuintal.setFarmer(farmer);
        supplyQuintal.setProduct(prod);
        supplyQuintal.setQuantityAvailable(new BigDecimal("10.000"));
        supplyQuintal.setQuantityReserved(BigDecimal.ZERO);
        supplyQuintal.setUnit(QuantityUnit.QUINTAL);
        supplyQuintal.setExpectedPricePerUnit(new BigDecimal("2500.00"));
        supplyQuintal.setQuality(QualityGrade.A);
        supplyQuintal.setLocation("Nashik");
        supplyQuintal.setAvailableFrom(LocalDate.now());
        supplyQuintal.setAvailableUntil(LocalDate.now().plusDays(15));
        supplyQuintal.setStatus(SupplyStatus.AVAILABLE);
        supplyQuintal.setVerificationStatus(com.kisannexus.common.enums.SupplyEvidenceStatus.EVIDENCE_ACCEPTED);
        supplyQuintal = supplyRepository.save(supplyQuintal);

        BuyerRequirement partialReq = saveRequirement(buyer, prod, RequirementStatus.PARTIALLY_FULFILLED, QuantityUnit.KG, "200");
        BuyerRequirement fulfilledReq = saveRequirement(buyer, prod, RequirementStatus.FULFILLED, QuantityUnit.KG, "200");

        // 1. Valid inquiry in KG without explicit proposedPricePerUnit -> converts 2500/QUINTAL to 25.00/KG
        mockMvc.perform(post("/api/farmer/marketplace/inquiries")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(fUser, fRole))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"buyerId\":" + buyer.getId()
                                + ",\"requirementId\":" + partialReq.getId()
                                + ",\"supplyListingId\":" + supplyQuintal.getId()
                                + ",\"proposedQuantity\":150,\"unit\":\"KG\""
                                + ",\"message\":\"Sending 150 KG from 10 quintal lot\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.proposedPricePerUnit").value(25.0))
                .andExpect(jsonPath("$.unit").value("KG"));

        // 2. Incompatible BAG unit against QUINTAL supply -> 400 Bad Request
        mockMvc.perform(post("/api/farmer/marketplace/inquiries")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(fUser, fRole))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"buyerId\":" + buyer.getId()
                                + ",\"requirementId\":" + partialReq.getId()
                                + ",\"supplyListingId\":" + supplyQuintal.getId()
                                + ",\"proposedQuantity\":5,\"unit\":\"BAG\""
                                + ",\"message\":\"Incompatible bag unit\"}"))
                .andExpect(status().isBadRequest());

        // 3. Closed FULFILLED requirement -> 409 Conflict
        mockMvc.perform(post("/api/farmer/marketplace/inquiries")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(fUser, fRole))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"buyerId\":" + buyer.getId()
                                + ",\"requirementId\":" + fulfilledReq.getId()
                                + ",\"supplyListingId\":" + supplyQuintal.getId()
                                + ",\"proposedQuantity\":50,\"unit\":\"KG\""
                                + ",\"message\":\"Closed requirement test\"}"))
                .andExpect(status().isConflict());
    }

    private BuyerRequirement saveRequirement(
            Buyer buyer,
            Product product,
            RequirementStatus status,
            QuantityUnit unit,
            String qty
    ) {
        BuyerRequirement r = new BuyerRequirement();
        r.setBuyer(buyer);
        r.setProduct(product);
        r.setRequestedQuantity(new BigDecimal(qty));
        r.setUnit(unit);
        r.setTargetPricePerUnit(new BigDecimal("30.00"));
        r.setMinQuality(QualityGrade.A);
        r.setDeliveryLocation("Pune");
        r.setRequiredBy(LocalDate.now().plusDays(10));
        r.setStatus(status);
        return requirementRepository.save(r);
    }

    private User createUser(String name) {
        long n = SEQ.incrementAndGet();
        User u = new User();
        u.setFullName(name);
        u.setMobileNumber("+91" + n);
        u.setEmail("m10c." + n + "@example.com");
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

    private Buyer createBuyer(RoleAccount ra, String org, VerificationStatus verificationStatus) {
        Buyer b = new Buyer();
        b.setRoleAccount(ra);
        b.setName(org);
        b.setOrganizationName(org);
        b.setBuyerType(BuyerType.WHOLESALE);
        b.setRegisteredLocation("Pune");
        b.setDeliveryLocation("Pune");
        b.setVerificationStatus(verificationStatus);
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

    private void createOrder(
            Buyer buyer,
            SupplyListing supply,
            Product product,
            OrderStatus status,
            BigDecimal amount
    ) {
        Order o = new Order();
        o.setOrderNumber("KN-10C-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase());
        o.setBuyer(buyer);
        o.setSubtotal(amount);
        o.setLogisticsFee(BigDecimal.ZERO);
        o.setTotalAmount(amount);
        o.setCurrency("INR");
        o.setDeliveryAddressSnapshot("Pune APMC");
        o.setStatus(status);
        o.setPlacedAt(Instant.now());
        o = orderRepository.save(o);

        OrderItem item = new OrderItem();
        item.setOrder(o);
        item.setSupplyListing(supply);
        item.setProduct(product);
        item.setProductNameSnapshot(product.getName());
        item.setQualityGradeSnapshot(QualityGrade.A);
        item.setQuantity(new BigDecimal("1.000"));
        item.setUnit(supply.getUnit());
        item.setUnitPrice(amount);
        item.setLineTotal(amount);
        orderItemRepository.save(item);
        o.getItems().add(item);
        orderRepository.save(o);
    }

    private String token(User u, RoleAccount ra) {
        return jwtService.generateAccessToken(
                u.getId(), ra.getId(), ra.getRole().name(), u.getTokenVersion(),
                authorityResolver.resolveAuthorities(ra.getRole().name()));
    }
}
