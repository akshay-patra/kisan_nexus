package com.kisannexus.farmers;

import com.kisannexus.buyers.*;
import com.kisannexus.common.enums.*;
import com.kisannexus.notifications.NotificationRepository;
import com.kisannexus.products.Product;
import com.kisannexus.products.ProductRepository;
import com.kisannexus.requirements.BuyerRequirement;
import com.kisannexus.requirements.RequirementRepository;
import com.kisannexus.security.AuthorityResolver;
import com.kisannexus.security.JwtService;
import com.kisannexus.supply.LocationEvidence;
import com.kisannexus.supply.LocationEvidenceRepository;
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
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class FarmerStage6IntegrationTest {

    @Autowired private WebApplicationContext context;
    @Autowired private UserRepository userRepository;
    @Autowired private RoleAccountRepository roleAccountRepository;
    @Autowired private FarmerRepository farmerRepository;
    @Autowired private BuyerRepository buyerRepository;
    @Autowired private BuyerCropPreferenceRepository cropPrefRepository;
    @Autowired private ProductRepository productRepository;
    @Autowired private SupplyRepository supplyRepository;
    @Autowired private LocationEvidenceRepository locationEvidenceRepository;
    @Autowired private RequirementRepository requirementRepository;
    @Autowired private NotificationRepository notificationRepository;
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
    void fullBuyerDiscoverySmartMatchingInquiryConnectionAndSecurityWorkflow() throws Exception {
        FarmerFixture farmerA = createFarmer("Farmer S6 A", "+919800000101");
        FarmerFixture farmerB = createFarmer("Farmer S6 B", "+919800000102");
        BuyerFixture publicBuyer = createBuyer(
                "Sahyadri Agro Wholesale", BuyerType.WHOLESALE, "Nashik, Maharashtra",
                VerificationStatus.VERIFIED, true, "+919800000201", "buyer.s6.pub@example.com");
        BuyerFixture privateBuyer = createBuyer(
                "Hidden Buyer Corp", BuyerType.PROCESSOR, "Pune, Maharashtra",
                VerificationStatus.VERIFIED, false, "+919800000202", "buyer.s6.priv@example.com");

        Product onion = new Product();
        onion.setName("S6-Onion-" + System.nanoTime());
        onion.setCategory("Vegetables");
        onion.setBaseUnit(QuantityUnit.KG);
        onion.setActive(true);
        onion = productRepository.save(onion);

        Product cotton = new Product();
        cotton.setName("S6-Cotton-" + System.nanoTime());
        cotton.setCategory("Cash Crops");
        cotton.setBaseUnit(QuantityUnit.QUINTAL);
        cotton.setActive(true);
        cotton = productRepository.save(cotton);

        BuyerCropPreference pref = new BuyerCropPreference();
        pref.setBuyer(publicBuyer.buyer());
        pref.setProduct(onion);
        pref.setCropName(onion.getName());
        pref.setPreferredVariety("Nashik Red");
        pref.setPreferredQuality(QualityGrade.A);
        pref.setMinQuantity(new BigDecimal("10"));
        pref.setMaxQuantity(new BigDecimal("50"));
        pref.setUnit(QuantityUnit.QUINTAL);
        cropPrefRepository.save(pref);

        // Farmer A's eligible onion supply
        SupplyListing supplyA = new SupplyListing();
        supplyA.setFarmer(farmerA.farmer());
        supplyA.setProduct(onion);
        supplyA.setCropVariety("Nashik Red");
        supplyA.setQuantityAvailable(new BigDecimal("30.000"));
        supplyA.setQuantityReserved(BigDecimal.ZERO);
        supplyA.setUnit(QuantityUnit.QUINTAL);
        supplyA.setExpectedPricePerUnit(new BigDecimal("2200.00"));
        supplyA.setCurrency("INR");
        supplyA.setQuality(QualityGrade.A);
        supplyA.setLocation("Lasalgaon, Nashik, Maharashtra");
        supplyA.setAvailableFrom(LocalDate.now());
        supplyA.setAvailableUntil(LocalDate.now().plusDays(20));
        supplyA.setStatus(SupplyStatus.AVAILABLE);
        supplyA.setVerificationStatus(SupplyEvidenceStatus.EVIDENCE_ACCEPTED);
        supplyA = supplyRepository.save(supplyA);

        // Farmer A private GPS evidence must never be exposed in public/buyer endpoints
        LocationEvidence gps = new LocationEvidence();
        gps.setSupplyListing(supplyA);
        gps.setFarmer(farmerA.farmer());
        gps.setLatitude(new BigDecimal("20.1432100"));
        gps.setLongitude(new BigDecimal("74.2291100"));
        gps.setAccuracyMeters(10);
        gps.setEvidenceSource("BROWSER_GPS");
        locationEvidenceRepository.save(gps);

        // Farmer B's onion supply (must be off-limits for Farmer A inquiries)
        SupplyListing supplyB = new SupplyListing();
        supplyB.setFarmer(farmerB.farmer());
        supplyB.setProduct(onion);
        supplyB.setQuantityAvailable(new BigDecimal("20.000"));
        supplyB.setQuantityReserved(BigDecimal.ZERO);
        supplyB.setUnit(QuantityUnit.QUINTAL);
        supplyB.setExpectedPricePerUnit(new BigDecimal("2100.00"));
        supplyB.setCurrency("INR");
        supplyB.setQuality(QualityGrade.A);
        supplyB.setLocation("Pune, Maharashtra");
        supplyB.setAvailableFrom(LocalDate.now());
        supplyB.setStatus(SupplyStatus.AVAILABLE);
        supplyB = supplyRepository.save(supplyB);

        // 1. Open strong matching requirement (different compatible unit KG vs QUINTAL to test UnitConverter)
        BuyerRequirement reqStrong = new BuyerRequirement();
        reqStrong.setBuyer(publicBuyer.buyer());
        reqStrong.setProduct(onion);
        reqStrong.setRequestedQuantity(new BigDecimal("2500.000")); // 25 QUINTAL <= 30 QUINTAL
        reqStrong.setUnit(QuantityUnit.KG);
        reqStrong.setTargetPricePerUnit(new BigDecimal("24.00")); // 2400/QUINTAL >= 2200/QUINTAL
        reqStrong.setMinQuality(QualityGrade.A);
        reqStrong.setDeliveryLocation("Nashik, Maharashtra");
        reqStrong.setVarietyPreference("Nashik Red");
        reqStrong.setDeliveryOrPickupMode("DELIVERY_REQUIRED");
        reqStrong.setRequiredBy(LocalDate.now().plusDays(5));
        reqStrong.setStatus(RequirementStatus.OPEN);
        reqStrong = requirementRepository.save(reqStrong);

        // 2. Open requirement with missing price (UNKNOWN price factor)
        BuyerRequirement reqMissingPrice = new BuyerRequirement();
        reqMissingPrice.setBuyer(publicBuyer.buyer());
        reqMissingPrice.setProduct(onion);
        reqMissingPrice.setRequestedQuantity(new BigDecimal("100.000"));
        reqMissingPrice.setUnit(QuantityUnit.QUINTAL); // Insufficient supply (30 < 100)
        reqMissingPrice.setTargetPricePerUnit(null);
        reqMissingPrice.setMinQuality(QualityGrade.B);
        reqMissingPrice.setDeliveryLocation("Mumbai, Maharashtra");
        reqMissingPrice.setRequiredBy(LocalDate.now().plusDays(10));
        reqMissingPrice.setStatus(RequirementStatus.OPEN);
        reqMissingPrice = requirementRepository.save(reqMissingPrice);

        // 3. Mismatched crop requirement + expired requirement
        BuyerRequirement reqCotton = new BuyerRequirement();
        reqCotton.setBuyer(publicBuyer.buyer());
        reqCotton.setProduct(cotton);
        reqCotton.setRequestedQuantity(new BigDecimal("20.000"));
        reqCotton.setUnit(QuantityUnit.QUINTAL);
        reqCotton.setMinQuality(QualityGrade.A);
        reqCotton.setDeliveryLocation("Nashik, Maharashtra");
        reqCotton.setRequiredBy(LocalDate.now().plusDays(5));
        reqCotton.setStatus(RequirementStatus.OPEN);
        requirementRepository.save(reqCotton);

        BuyerRequirement reqExpired = new BuyerRequirement();
        reqExpired.setBuyer(publicBuyer.buyer());
        reqExpired.setProduct(onion);
        reqExpired.setRequestedQuantity(new BigDecimal("5.000"));
        reqExpired.setUnit(QuantityUnit.QUINTAL);
        reqExpired.setMinQuality(QualityGrade.A);
        reqExpired.setRequiredBy(LocalDate.now().minusDays(1));
        reqExpired.setExpiresAt(LocalDate.now().minusDays(1));
        reqExpired.setStatus(RequirementStatus.OPEN);
        reqExpired = requirementRepository.save(reqExpired);

        // A. Discover Buyers filters & privacy protection
        MvcResult buyersRes = mockMvc.perform(get("/api/farmer/marketplace/buyers")
                        .param("crop", onion.getName())
                        .param("buyerCategory", "WHOLESALE")
                        .param("verifiedOnly", "true")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerA.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.buyers[*].buyerId", hasItem(publicBuyer.buyer().getId().intValue())))
                .andExpect(jsonPath("$.buyers[*].buyerId", not(hasItem(privateBuyer.buyer().getId().intValue()))))
                .andReturn();
        String buyersBody = buyersRes.getResponse().getContentAsString();
        assertFalse(buyersBody.contains("buyer.s6.pub@example.com"));
        assertFalse(buyersBody.contains("+919800000201"));

        // Private buyer direct access denied
        mockMvc.perform(get("/api/farmer/marketplace/buyers/" + privateBuyer.buyer().getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerA.token()))
                .andExpect(status().isForbidden());

        // B. Explore Requirements excludes expired requirement by default
        mockMvc.perform(get("/api/farmer/marketplace/requirements")
                        .param("q", onion.getName())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerA.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.requirements[*].requirementId", hasItem(reqStrong.getId().intValue())))
                .andExpect(jsonPath("$.requirements[*].requirementId", not(hasItem(reqExpired.getId().intValue()))));

        // C. Smart Matching evaluates rules transparently & marks missing price UNKNOWN
        MvcResult matchesRes = mockMvc.perform(get("/api/farmer/marketplace/matches")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerA.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.weights.CROP").value(25))
                .andExpect(jsonPath("$.matches[0].matchTier").value("STRONG_MATCH"))
                .andExpect(jsonPath("$.matches[0].score").value(greaterThanOrEqualTo(80.0)))
                .andReturn();
        JsonNode matchesJson = objectMapper.readTree(matchesRes.getResponse().getContentAsString());
        assertFalse(matchesRes.getResponse().getContentAsString().contains("20.1432100"));

        long strongMatchId = matchesJson.get("matches").get(0).get("matchId").asLong();
        // Verify missing price on reqMissingPrice stays UNKNOWN
        JsonNode missingPriceMatch = null;
        for (JsonNode n : matchesJson.get("matches")) {
            if (n.get("requirementId").asLong() == reqMissingPrice.getId()) {
                missingPriceMatch = n;
                break;
            }
        }
        assertNotNull(missingPriceMatch);
        assertTrue(missingPriceMatch.get("missingFields").toString().contains("requirementTargetPrice"));

        // D. Match Detail marks SUGGESTED -> VIEWED and returns explanation breakdown
        mockMvc.perform(get("/api/farmer/marketplace/matches/" + strongMatchId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerA.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.match.matchStatus").value("VIEWED"))
                .andExpect(jsonPath("$.match.factors", hasSize(7)));

        // E. Inquiries validation: Farmer B supply forbidden, insufficient qty rejected, expired req rejected
        mockMvc.perform(post("/api/farmer/marketplace/inquiries")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerA.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "buyerId": %d,
                                  "requirementId": %d,
                                  "supplyListingId": %d,
                                  "proposedQuantity": 5,
                                  "unit": "QUINTAL",
                                  "message": "Unauthorized supply attempt"
                                }
                                """.formatted(publicBuyer.buyer().getId(), reqStrong.getId(), supplyB.getId())))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/farmer/marketplace/inquiries")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerA.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "buyerId": %d,
                                  "requirementId": %d,
                                  "supplyListingId": %d,
                                  "proposedQuantity": 500,
                                  "unit": "QUINTAL",
                                  "message": "Exceeds 30 QUINTAL available"
                                }
                                """.formatted(publicBuyer.buyer().getId(), reqStrong.getId(), supplyA.getId())))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/farmer/marketplace/inquiries")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerA.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "buyerId": %d,
                                  "requirementId": %d,
                                  "supplyListingId": %d,
                                  "proposedQuantity": 5,
                                  "unit": "QUINTAL",
                                  "message": "Expired requirement check"
                                }
                                """.formatted(publicBuyer.buyer().getId(), reqExpired.getId(), supplyA.getId())))
                .andExpect(status().isConflict());

        // Valid Inquiry submit -> SENT, notifies buyer, does NOT auto-create connection
        MvcResult inqRes = mockMvc.perform(post("/api/farmer/marketplace/inquiries")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerA.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "buyerId": %d,
                                  "requirementId": %d,
                                  "supplyListingId": %d,
                                  "proposedQuantity": 25,
                                  "unit": "QUINTAL",
                                  "proposedPricePerUnit": 2250,
                                  "message": "Fresh cured Nashik Red onions ready for dispatch."
                                }
                                """.formatted(publicBuyer.buyer().getId(), reqStrong.getId(), supplyA.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("SENT"))
                .andExpect(jsonPath("$.messages", hasSize(1)))
                .andReturn();
        long inquiryId = objectMapper.readTree(inqRes.getResponse().getContentAsString()).get("inquiryId").asLong();

        // Duplicate inquiry rejected
        mockMvc.perform(post("/api/farmer/marketplace/inquiries")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerA.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "buyerId": %d,
                                  "requirementId": %d,
                                  "supplyListingId": %d,
                                  "proposedQuantity": 10,
                                  "unit": "QUINTAL",
                                  "message": "Duplicate active inquiry"
                                }
                                """.formatted(publicBuyer.buyer().getId(), reqStrong.getId(), supplyA.getId())))
                .andExpect(status().isConflict());

        // Inquiry did NOT auto-create a connection
        mockMvc.perform(get("/api/farmer/marketplace/connections")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerA.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        // Buyer responds -> Farmer receives response & notification + sends follow-up
        mockMvc.perform(post("/api/buyer/interactions/inquiries/" + inquiryId + "/respond")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + publicBuyer.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "status": "RESPONDED",
                                  "responseMessage": "Quality looks great. Can you pack in 50kg mesh bags?"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RESPONDED"))
                .andExpect(jsonPath("$.messages", hasSize(2)));

        assertTrue(notificationRepository.findByUserIdOrderByCreatedAtDesc(farmerA.user().getId())
                .stream().anyMatch(n -> "BUYER_INQUIRY_RESPONSE".equals(n.getNotificationType())));

        mockMvc.perform(post("/api/farmer/marketplace/inquiries/" + inquiryId + "/messages")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerA.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"body\":\"Yes, 50kg mesh bags are ready.\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.messages", hasSize(3)));

        // F. Explicit Buyer Connection flow: Farmer requests PENDING -> cannot self-accept -> Buyer accepts -> Farmer closes
        MvcResult connRes = mockMvc.perform(post("/api/farmer/marketplace/connections")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerA.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "buyerId": %d,
                                  "requestNote": "Looking for seasonal onion supply partnership"
                                }
                                """.formatted(publicBuyer.buyer().getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andReturn();
        long connectionId = objectMapper.readTree(connRes.getResponse().getContentAsString()).get("connectionId").asLong();

        mockMvc.perform(patch("/api/farmer/marketplace/connections/" + connectionId + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerA.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"ACCEPTED\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/buyer/interactions/connections/" + connectionId + "/respond")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + publicBuyer.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"ACCEPTED\",\"note\":\"Welcome as regular supplier\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"));

        mockMvc.perform(patch("/api/farmer/marketplace/connections/" + connectionId + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerA.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"CLOSED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CLOSED"));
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
        f.setFarmLocation("Nashik, Maharashtra");
        f.setVerificationStatus(VerificationStatus.VERIFIED);
        f = farmerRepository.save(f);

        String token = jwtService.generateAccessToken(
                u.getId(), ra.getId(), UserRole.FARMER.name(), u.getTokenVersion(),
                authorityResolver.resolveAuthorities(UserRole.FARMER.name()));
        return new FarmerFixture(u, ra, f, token);
    }

    private BuyerFixture createBuyer(
            String orgName,
            BuyerType type,
            String regLocation,
            VerificationStatus verStatus,
            boolean profilePublic,
            String mobile,
            String email
    ) {
        User u = new User();
        u.setFullName(orgName + " Contact");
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
        b.setBuyerType(type);
        b.setRegisteredLocation(regLocation);
        b.setDeliveryLocation(regLocation);
        b.setBillingAddress("Secret Private Billing Address 99");
        b.setVerificationStatus(verStatus);
        b.setProfilePublic(profilePublic);
        b.setDeliveryPreference("DELIVERY_REQUIRED");
        b = buyerRepository.save(b);

        String token = jwtService.generateAccessToken(
                u.getId(), ra.getId(), UserRole.BUYER.name(), u.getTokenVersion(),
                authorityResolver.resolveAuthorities(UserRole.BUYER.name()));
        return new BuyerFixture(u, ra, b, token);
    }

    private record FarmerFixture(User user, RoleAccount roleAccount, Farmer farmer, String token) {
    }

    private record BuyerFixture(User user, RoleAccount roleAccount, Buyer buyer, String token) {
    }
}
