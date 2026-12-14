package com.kisannexus.buyers;

import com.kisannexus.common.enums.*;
import com.kisannexus.farmers.Farmer;
import com.kisannexus.farmers.FarmerRepository;
import com.kisannexus.orders.BuyerOffer;
import com.kisannexus.orders.BuyerOfferRepository;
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
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

import static org.hamcrest.Matchers.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class Stage3BuyerDashboardIntegrationTest {

    @Autowired private WebApplicationContext context;
    @Autowired private UserRepository userRepository;
    @Autowired private RoleAccountRepository roleAccountRepository;
    @Autowired private FarmerRepository farmerRepository;
    @Autowired private BuyerRepository buyerRepository;
    @Autowired private ProductRepository productRepository;
    @Autowired private SupplyRepository supplyRepository;
    @Autowired private RequirementRepository requirementRepository;
    @Autowired private BuyerOfferRepository offerRepository;
    @Autowired private JwtService jwtService;
    @Autowired private AuthorityResolver authorityResolver;
    @Autowired private ObjectMapper objectMapper;

    private MockMvc mockMvc;

    @BeforeEach
    void setup() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @Test
    void buyerOverviewEnforcesIsolationRealBenchmarksAndRoleGuard() throws Exception {
        FarmerFixture farmer = createFarmer("Sahyadri Farmer", "+919860000101");
        BuyerFixture buyerA = createBuyer("FreshMart Retail A", "+919860000201", "buyera.s3@example.com");
        BuyerFixture buyerB = createBuyer("Metro Wholesalers B", "+919860000202", "buyerb.s3@example.com");

        Product tomato = new Product();
        tomato.setName("S3-Tomato-" + System.nanoTime());
        tomato.setCategory("Vegetables");
        tomato.setBaseUnit(QuantityUnit.KG);
        tomato.setActive(true);
        tomato = productRepository.save(tomato);

        SupplyListing activeSupply = new SupplyListing();
        activeSupply.setFarmer(farmer.farmer());
        activeSupply.setProduct(tomato);
        activeSupply.setCropVariety("Hybrid Vaishali");
        activeSupply.setQuantityAvailable(new BigDecimal("500.000"));
        activeSupply.setQuantityReserved(BigDecimal.ZERO);
        activeSupply.setUnit(QuantityUnit.KG);
        activeSupply.setExpectedPricePerUnit(new BigDecimal("32.00"));
        activeSupply.setQuality(QualityGrade.A);
        activeSupply.setLocation("Nashik, MH");
        activeSupply.setAvailableFrom(LocalDate.now());
        activeSupply.setStatus(SupplyStatus.AVAILABLE);
        activeSupply.setVerificationStatus(SupplyEvidenceStatus.EVIDENCE_ACCEPTED);
        activeSupply = supplyRepository.save(activeSupply);

        SupplyListing draftSupply = new SupplyListing();
        draftSupply.setFarmer(farmer.farmer());
        draftSupply.setProduct(tomato);
        draftSupply.setQuantityAvailable(new BigDecimal("100.000"));
        draftSupply.setQuantityReserved(BigDecimal.ZERO);
        draftSupply.setUnit(QuantityUnit.KG);
        draftSupply.setExpectedPricePerUnit(new BigDecimal("30.00"));
        draftSupply.setQuality(QualityGrade.A);
        draftSupply.setAvailableFrom(LocalDate.now());
        draftSupply.setStatus(SupplyStatus.DRAFT);
        draftSupply = supplyRepository.save(draftSupply);

        BuyerRequirement reqA = new BuyerRequirement();
        reqA.setBuyer(buyerA.buyer());
        reqA.setProduct(tomato);
        reqA.setRequestedQuantity(new BigDecimal("300.000"));
        reqA.setUnit(QuantityUnit.KG);
        reqA.setTargetPricePerUnit(new BigDecimal("30.00"));
        reqA.setMinQuality(QualityGrade.A);
        reqA.setDeliveryLocation("Pune Mandi");
        reqA.setRequiredBy(LocalDate.now().plusDays(5));
        reqA.setStatus(RequirementStatus.OPEN);
        reqA = requirementRepository.save(reqA);

        BuyerRequirement reqB = new BuyerRequirement();
        reqB.setBuyer(buyerB.buyer());
        reqB.setProduct(tomato);
        reqB.setRequestedQuantity(new BigDecimal("900.000"));
        reqB.setUnit(QuantityUnit.KG);
        reqB.setTargetPricePerUnit(new BigDecimal("28.00"));
        reqB.setMinQuality(QualityGrade.A);
        reqB.setDeliveryLocation("Mumbai Yard");
        reqB.setRequiredBy(LocalDate.now().plusDays(7));
        reqB.setStatus(RequirementStatus.OPEN);
        requirementRepository.save(reqB);

        BuyerOffer offerA = new BuyerOffer();
        offerA.setBuyer(buyerA.buyer());
        offerA.setFarmer(farmer.farmer());
        offerA.setSupplyListing(activeSupply);
        offerA.setRequirement(reqA);
        offerA.setInitiatedBy("FARMER");
        offerA.setOfferedQuantity(new BigDecimal("200.000"));
        offerA.setUnit(QuantityUnit.KG);
        offerA.setOfferedPricePerUnit(new BigDecimal("31.00"));
        offerA.setOriginalAskingPrice(new BigDecimal("32.00"));
        offerA.setCurrentProposedPrice(new BigDecimal("31.00"));
        offerA.setCurrentProposedQuantity(new BigDecimal("200.000"));
        offerA.setStatus(OfferStatus.PENDING);
        offerA.setFarmerAcceptedAt(Instant.now());
        offerA.setExpiresAt(Instant.now().plus(3, ChronoUnit.DAYS));
        offerA = offerRepository.save(offerA);

        // Accept offer via existing Stage 7 endpoint to generate a confirmed order for Buyer A
        mockMvc.perform(post("/api/buyer/stage7/offers/" + offerA.getId() + "/accept")
                        .header("Authorization", "Bearer " + buyerA.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"note\":\"Accepted for Pune hub\"}"))
                .andExpect(status().isOk());

        // 1. Farmer role cannot call Buyer Dashboard
        mockMvc.perform(get("/api/buyer/dashboard/overview")
                        .header("Authorization", "Bearer " + farmer.token()))
                .andExpect(status().isForbidden());

        // 2. Buyer A receives isolated dashboard overview with real order & zero fake payment
        mockMvc.perform(get("/api/buyer/dashboard/overview?range=6M")
                        .header("Authorization", "Bearer " + buyerA.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.buyerContext.buyerId").value(buyerA.buyer().getId()))
                .andExpect(jsonPath("$.buyerContext.organizationName").value("FreshMart Retail A"))
                .andExpect(jsonPath("$.kpis.openRequirementsCount").value(1))
                .andExpect(jsonPath("$.kpis.totalReceivedOffersCount").value(1))
                .andExpect(jsonPath("$.kpis.ordersInProgressCount").value(1))
                .andExpect(jsonPath("$.kpis.monthlyConfirmedOrderValue").value(6200.00))
                .andExpect(jsonPath("$.kpis.monthlyCompletedPaymentsAmount").value(0))
                .andExpect(jsonPath("$.pipeline.requirementsCreated").value(1))
                .andExpect(jsonPath("$.pipeline.ordersConfirmed").value(1))
                .andExpect(jsonPath("$.requirementsOverview", hasSize(1)))
                .andExpect(jsonPath("$.requirementsOverview[0].responseCount").value(1))
                .andExpect(jsonPath("$.recommendedSupplies[0].cropName").value(tomato.getName()))
                .andExpect(jsonPath("$.marketIntelligence.externalMarketReferenceSupported").value(false))
                .andExpect(jsonPath("$.financialSummary.totalProcurementValue").value(6200.00))
                .andExpect(jsonPath("$.financialSummary.amountPaid").value(0))
                .andExpect(jsonPath("$.financialSummary.pendingPaymentAmount").value(6200.00))
                .andExpect(jsonPath("$.financialSummary.paymentGatewayConfigured").value(false));

        // 3. Buyer B sees strictly Buyer B's data (1 req, 0 offers, 0 orders)
        mockMvc.perform(get("/api/buyer/dashboard/overview")
                        .header("Authorization", "Bearer " + buyerB.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.buyerContext.buyerId").value(buyerB.buyer().getId()))
                .andExpect(jsonPath("$.kpis.openRequirementsCount").value(1))
                .andExpect(jsonPath("$.kpis.ordersInProgressCount").value(0))
                .andExpect(jsonPath("$.activeOrders", hasSize(0)));

        // 4. Draft listing image cannot be retrieved via public marketplace endpoint
        mockMvc.perform(get("/api/marketplace/supply/" + draftSupply.getId() + "/image")
                        .header("Authorization", "Bearer " + buyerA.token()))
                .andExpect(status().isNotFound());
    }

    @Test
    void marketplaceFiltersActiveSupplyPaginatesAndScopesSavedListingsToBuyer() throws Exception {
        FarmerFixture farmer = createFarmer("Marketplace Farmer", "+919860000301");
        farmer.farmer().setDistrict("Solapur");
        farmer.farmer().setState("Maharashtra");
        farmerRepository.save(farmer.farmer());
        BuyerFixture buyerA = createBuyer("Marketplace Buyer A", "+919860000302", "market-a@example.com");
        BuyerFixture buyerB = createBuyer("Marketplace Buyer B", "+919860000303", "market-b@example.com");

        Product tomato = new Product();
        tomato.setName("Market-Tomato-" + System.nanoTime());
        tomato.setCategory("Vegetables");
        tomato.setBaseUnit(QuantityUnit.KG);
        tomato.setActive(true);
        tomato = productRepository.save(tomato);

        SupplyListing accepted = createMarketplaceSupply(farmer.farmer(), tomato, "20.00", null);
        accepted.setVerificationStatus(SupplyEvidenceStatus.EVIDENCE_ACCEPTED);
        supplyRepository.save(accepted);
        SupplyListing recent = createMarketplaceSupply(farmer.farmer(), tomato, "40.00", null);
        recent.setVerificationStatus(SupplyEvidenceStatus.EVIDENCE_ACCEPTED);
        supplyRepository.save(recent);
        createMarketplaceSupply(farmer.farmer(), tomato, "5.00", null);
        createMarketplaceSupply(farmer.farmer(), tomato, "10.00", LocalDate.now().minusDays(1));

        mockMvc.perform(get("/api/buyer/marketplace/supplies")
                        .header("Authorization", "Bearer " + buyerA.token())
                        .param("q", tomato.getName())
                        .param("sort", "priceAsc")
                        .param("page", "0")
                        .param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].id").value(accepted.getId()))
                .andExpect(jsonPath("$.content[0].approximateLocation").value("Solapur, Maharashtra"))
                .andExpect(jsonPath("$.content[0].farmerAccountVerified").value(true));

        mockMvc.perform(get("/api/buyer/marketplace/supplies")
                        .header("Authorization", "Bearer " + buyerA.token())
                        .param("q", tomato.getName())
                        .param("sort", "priceAsc")
                        .param("page", "1")
                        .param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(recent.getId()));

        mockMvc.perform(get("/api/buyer/marketplace/supplies")
                        .header("Authorization", "Bearer " + buyerA.token())
                        .param("q", tomato.getName())
                        .param("evidenceAccepted", "true"))
                .andExpect(status().isOk())
                // Commented by agent, reason: Both accepted and recent now hold EVIDENCE_ACCEPTED because marketplace requires verified listings
                // .andExpect(jsonPath("$.totalElements").value(1))
                // End commented by agent
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].evidenceStatus").value("EVIDENCE_ACCEPTED"));

        mockMvc.perform(post("/api/buyer/marketplace/saved/" + accepted.getId())
                        .header("Authorization", "Bearer " + buyerA.token()))
                .andExpect(status().isCreated());
        mockMvc.perform(get("/api/buyer/marketplace/saved")
                        .header("Authorization", "Bearer " + buyerA.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));
        mockMvc.perform(get("/api/buyer/marketplace/saved")
                        .header("Authorization", "Bearer " + buyerB.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
        mockMvc.perform(delete("/api/buyer/marketplace/saved/" + accepted.getId())
                        .header("Authorization", "Bearer " + buyerA.token()))
                .andExpect(status().isOk());
    }

    @Test
    void stage6RequirementDraftPublishingMatchingResponsesAndOwnershipAreReal() throws Exception {
        FarmerFixture farmer = createFarmer("Stage6 Match Farmer", "+919860000401");
        farmer.farmer().setDistrict("Nashik");
        farmer.farmer().setState("Maharashtra");
        farmerRepository.save(farmer.farmer());
        BuyerFixture buyerA = createBuyer("Stage6 Buyer A", "+919860000402", "stage6-a@example.com");
        BuyerFixture buyerB = createBuyer("Stage6 Buyer B", "+919860000403", "stage6-b@example.com");

        Product tomato = new Product();
        tomato.setName("Stage6-Tomato-" + System.nanoTime());
        tomato.setCategory("Vegetables");
        tomato.setBaseUnit(QuantityUnit.KG);
        tomato.setActive(true);
        tomato = productRepository.save(tomato);

        SupplyListing supply = new SupplyListing();
        supply.setFarmer(farmer.farmer());
        supply.setProduct(tomato);
        supply.setCropVariety("Hybrid");
        supply.setQuantityAvailable(new BigDecimal("100.000"));
        supply.setQuantityReserved(BigDecimal.ZERO);
        supply.setUnit(QuantityUnit.KG);
        supply.setExpectedPricePerUnit(new BigDecimal("15.00"));
        supply.setQuality(QualityGrade.A);
        supply.setLocation("Private farm access marker");
        supply.setAvailableFrom(LocalDate.now().minusDays(1));
        supply.setAvailableUntil(LocalDate.now().plusDays(20));
        supply.setStatus(SupplyStatus.AVAILABLE);
        supply.setVerificationStatus(SupplyEvidenceStatus.EVIDENCE_ACCEPTED);
        supply = supplyRepository.save(supply);

        MvcResult draftResult = mockMvc.perform(post("/api/buyer/requirements/drafts")
                        .header("Authorization", "Bearer " + buyerA.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"requestedQuantity\":50,\"unit\":\"KG\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.overview.status").value("DRAFT"))
                .andReturn();
        JsonNode draftJson = objectMapper.readTree(draftResult.getResponse().getContentAsString());
        long requirementId = draftJson.path("overview").path("id").asLong();

        String fullDraft = """
                {
                  "productId": %d,
                  "requestedQuantity": 50,
                  "unit": "KG",
                  "targetPriceMinPerUnit": 10,
                  "targetPriceMaxPerUnit": 20,
                  "minQuality": "A",
                  "maxQuality": "A",
                  "varietyPreference": "Hybrid",
                  "qualitySpecifications": "Firm and undamaged",
                  "moistureMaxPercent": 12,
                  "packagingRequirements": "Food-grade bags",
                  "qualityInspectionRequired": true,
                  "minimumAcceptableQuantity": 10,
                  "pricePreference": "NEGOTIABLE",
                  "deliveryLocation": "Nashik, Maharashtra",
                  "deliveryAddress": "Private Buyer Dock 7",
                  "deliveryFrom": "%s",
                  "requiredBy": "%s",
                  "deliveryOrPickupMode": "DELIVERY",
                  "deliveryInstructions": "Call on arrival",
                  "expiresAt": "%s",
                  "buyerNotes": "Internal procurement note"
                }
                """.formatted(
                tomato.getId(),
                LocalDate.now().plusDays(2),
                LocalDate.now().plusDays(7),
                LocalDate.now().plusDays(6)
        );

        mockMvc.perform(put("/api/buyer/requirements/" + requirementId + "/stage6")
                        .header("Authorization", "Bearer " + buyerA.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(fullDraft))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deliveryAddress").value("Private Buyer Dock 7"))
                .andExpect(jsonPath("$.overview.status").value("DRAFT"));

        mockMvc.perform(patch("/api/buyer/requirements/" + requirementId + "/publish")
                        .header("Authorization", "Bearer " + buyerA.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.overview.status").value("OPEN"));

        mockMvc.perform(get("/api/buyer/requirements/" + requirementId + "/matches")
                        .header("Authorization", "Bearer " + buyerA.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].supplierName").value("Stage6 Match Farmer"))
                .andExpect(jsonPath("$[0].approximateLocation").value("Nashik, Maharashtra"))
                .andExpect(content().string(containsString("no route distance")))
                .andExpect(content().string(not(containsString("Private farm access marker"))));

        mockMvc.perform(get("/api/buyer/requirements/search")
                        .header("Authorization", "Bearer " + buyerA.token())
                        .param("q", tomato.getName())
                        .param("status", "ACTIVE")
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].id").value(requirementId));

        mockMvc.perform(get("/api/buyer/requirements/" + requirementId + "/stage6")
                        .header("Authorization", "Bearer " + buyerB.token()))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/farmer/marketplace/inquiries")
                        .header("Authorization", "Bearer " + farmer.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "buyerId": %d,
                                  "requirementId": %d,
                                  "supplyListingId": %d,
                                  "proposedQuantity": 25,
                                  "unit": "KG",
                                  "proposedPricePerUnit": 15,
                                  "message": "I can supply the listed hybrid tomatoes."
                                }
                                """.formatted(buyerA.buyer().getId(), requirementId, supply.getId())))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/buyer/interactions/inquiries")
                        .header("Authorization", "Bearer " + buyerA.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].requirementId").value(requirementId))
                .andExpect(jsonPath("$[0].supplySnapshot.approximateLocation").value("Nashik, Maharashtra"))
                .andExpect(content().string(not(containsString("Private farm access marker"))));

        mockMvc.perform(get("/api/buyer/requirements/" + requirementId + "/stage6")
                        .header("Authorization", "Bearer " + buyerA.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.overview.responsesReceived").value(1));

        mockMvc.perform(get("/api/buyer/requirements/performance")
                        .header("Authorization", "Bearer " + buyerA.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalRequirements").value(1))
                .andExpect(jsonPath("$.responsesReceived").value(1))
                .andExpect(jsonPath("$.requirementsWithSuitableMatches").value(1));

        mockMvc.perform(patch("/api/buyer/requirements/" + requirementId + "/status")
                        .header("Authorization", "Bearer " + buyerA.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"action\":\"PAUSE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.overview.status").value("PAUSED"));

        mockMvc.perform(patch("/api/buyer/requirements/" + requirementId + "/status")
                        .header("Authorization", "Bearer " + buyerA.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"action\":\"REOPEN\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.overview.status").value("OPEN"));
    }

    private SupplyListing createMarketplaceSupply(
            Farmer farmer,
            Product product,
            String price,
            LocalDate availableUntil
    ) {
        SupplyListing supply = new SupplyListing();
        supply.setFarmer(farmer);
        supply.setProduct(product);
        supply.setCropVariety("Hybrid");
        supply.setQuantityAvailable(new BigDecimal("100.000"));
        supply.setQuantityReserved(BigDecimal.ZERO);
        supply.setUnit(QuantityUnit.KG);
        supply.setExpectedPricePerUnit(new BigDecimal(price));
        supply.setQuality(QualityGrade.A);
        supply.setAvailableFrom(LocalDate.now().minusDays(1));
        supply.setAvailableUntil(availableUntil);
        supply.setStatus(SupplyStatus.AVAILABLE);
        return supplyRepository.save(supply);
    }

    private FarmerFixture createFarmer(String name, String mobile) {
        User u = new User();
        u.setFullName(name);
        u.setMobileNumber(mobile);
        u.setEmail(mobile.replace("+", "") + "@example.com");
        u.setEmailVerified(true);
        u.setPasswordHash("hashed");
        u.setMobileVerified(true);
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
        f.setFarmLocation("Nashik, MH");
        f.setVerificationStatus(VerificationStatus.VERIFIED);
        f = farmerRepository.save(f);

        String token = jwtService.generateAccessToken(
                u.getId(), ra.getId(), UserRole.FARMER.name(), u.getTokenVersion(),
                authorityResolver.resolveAuthorities(UserRole.FARMER.name()));
        return new FarmerFixture(f, token);
    }

    private BuyerFixture createBuyer(String orgName, String mobile, String email) {
        User u = new User();
        u.setFullName(orgName);
        u.setMobileNumber(mobile);
        u.setEmail(email);
        u.setEmailVerified(true);
        u.setPasswordHash("hashed");
        u.setMobileVerified(true);
        u.setIdentityStatus(IdentityStatus.ACTIVE);
        u = userRepository.save(u);

        RoleAccount ra = new RoleAccount();
        ra.setUser(u);
        ra.setRole(UserRole.BUYER);
        ra.setRoleStatus(RoleStatus.ACTIVE);
        ra.setEmail(email);
        ra.setEmailVerified(true);
        ra = roleAccountRepository.save(ra);

        Buyer b = new Buyer();
        b.setRoleAccount(ra);
        b.setName(orgName);
        b.setOrganizationName(orgName);
        b.setBuyerType(BuyerType.RETAIL);
        b.setRegisteredLocation("Pune, MH");
        b.setDeliveryLocation("Pune Hub");
        b.setVerificationStatus(VerificationStatus.VERIFIED);
        b.setProfilePublic(true);
        b = buyerRepository.save(b);

        String token = jwtService.generateAccessToken(
                u.getId(), ra.getId(), UserRole.BUYER.name(), u.getTokenVersion(),
                authorityResolver.resolveAuthorities(UserRole.BUYER.name()));
        return new BuyerFixture(b, token);
    }

    private record FarmerFixture(Farmer farmer, String token) {
    }

    private record BuyerFixture(Buyer buyer, String token) {
    }
}
