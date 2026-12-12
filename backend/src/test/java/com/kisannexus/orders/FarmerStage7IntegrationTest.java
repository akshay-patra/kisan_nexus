package com.kisannexus.orders;

import com.kisannexus.buyers.Buyer;
import com.kisannexus.buyers.BuyerRepository;
import com.kisannexus.common.enums.*;
import com.kisannexus.farmers.Farmer;
import com.kisannexus.farmers.FarmerRepository;
import com.kisannexus.notifications.NotificationRepository;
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
import java.time.temporal.ChronoUnit;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class FarmerStage7IntegrationTest {

    @Autowired private WebApplicationContext context;
    @Autowired private UserRepository userRepository;
    @Autowired private RoleAccountRepository roleAccountRepository;
    @Autowired private FarmerRepository farmerRepository;
    @Autowired private BuyerRepository buyerRepository;
    @Autowired private ProductRepository productRepository;
    @Autowired private SupplyRepository supplyRepository;
    @Autowired private BuyerOfferRepository offerRepository;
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
    void fullOfferNegotiationOrderFulfilmentLogisticsIssuesAndSecurityWorkflow() throws Exception {
        FarmerFixture farmerA = createFarmer("Farmer S7 A", "+919850000101");
        FarmerFixture farmerB = createFarmer("Farmer S7 B", "+919850000102");
        BuyerFixture buyer = createBuyer("Sahyadri Retail S7", "+919850000201", "buyer.s7@example.com");

        Product wheat = new Product();
        wheat.setName("S7-Wheat-" + System.nanoTime());
        wheat.setCategory("Grains");
        wheat.setBaseUnit(QuantityUnit.QUINTAL);
        wheat.setActive(true);
        wheat = productRepository.save(wheat);

        SupplyListing supply = new SupplyListing();
        supply.setFarmer(farmerA.farmer());
        supply.setProduct(wheat);
        supply.setCropVariety("Lokwan");
        supply.setQuantityAvailable(new BigDecimal("40.000"));
        supply.setQuantityReserved(BigDecimal.ZERO);
        supply.setUnit(QuantityUnit.QUINTAL);
        supply.setExpectedPricePerUnit(new BigDecimal("2500.00"));
        supply.setCurrency("INR");
        supply.setQuality(QualityGrade.A);
        supply.setLocation("Nashik, Maharashtra");
        supply.setAvailableFrom(LocalDate.now());
        supply.setAvailableUntil(LocalDate.now().plusDays(15));
        supply.setStatus(SupplyStatus.AVAILABLE);
        supply = supplyRepository.save(supply);

        // 1. Buyer submits offer -> Farmer notified
        MvcResult offerRes = mockMvc.perform(post("/api/buyer/stage7/offers")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyer.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "supplyListingId": %d,
                                  "offeredQuantity": 20,
                                  "unit": "QUINTAL",
                                  "offeredPricePerUnit": 2350,
                                  "deliveryTerms": "Pickup from farm gate",
                                  "message": "Interested in 20 quintals"
                                }
                                """.formatted(supply.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.history", hasSize(1)))
                .andReturn();
        long offerId = objectMapper.readTree(offerRes.getResponse().getContentAsString()).get("offerId").asLong();

        assertTrue(notificationRepository.findByUserIdOrderByCreatedAtDesc(farmerA.user().getId())
                .stream().anyMatch(n -> "BUYER_OFFER_RECEIVED".equals(n.getNotificationType())));

        // Duplicate active offer rejected
        mockMvc.perform(post("/api/buyer/stage7/offers")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyer.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "supplyListingId": %d,
                                  "offeredQuantity": 5,
                                  "unit": "QUINTAL",
                                  "offeredPricePerUnit": 2400
                                }
                                """.formatted(supply.getId())))
                .andExpect(status().isConflict());

        // 2. Farmer submits counter-offer -> immutable history -> Farmer cannot self-accept before buyer agrees
        mockMvc.perform(post("/api/farmer/stage7/offers/" + offerId + "/counter")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerA.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "proposedPricePerUnit": 2450,
                                  "proposedQuantity": 20,
                                  "deliveryTerms": "50kg jute sacks at Nashik gate",
                                  "message": "Best price 2450 per quintal"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COUNTERED"))
                .andExpect(jsonPath("$.currentProposedPrice").value(2450))
                .andExpect(jsonPath("$.history", hasSize(2)));

        mockMvc.perform(post("/api/farmer/stage7/offers/" + offerId + "/accept")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerA.token()))
                .andExpect(status().isConflict());

        // 3. Buyer accepts counter-offer -> atomic CONFIRMED order creation + supply reserved!
        MvcResult acceptRes = mockMvc.perform(post("/api/buyer/stage7/offers/" + offerId + "/accept")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyer.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONVERTED_TO_ORDER"))
                .andExpect(jsonPath("$.createdOrderId").isNumber())
                .andReturn();
        long orderId = objectMapper.readTree(acceptRes.getResponse().getContentAsString()).get("createdOrderId").asLong();

        // Supply reserved atomically (40 - 20 = 20 unreserved)
        SupplyListing reloadedSupply = supplyRepository.findById(supply.getId()).orElseThrow();
        assertEquals(0, reloadedSupply.getQuantityReserved().compareTo(new BigDecimal("20.000")));
        assertEquals(SupplyStatus.PARTIALLY_ALLOCATED, reloadedSupply.getStatus());

        // Duplicate accept/order creation blocked
        mockMvc.perform(post("/api/buyer/stage7/offers/" + offerId + "/accept")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyer.token()))
                .andExpect(status().isConflict());

        // Cross-farmer unauthorized order access denied (403)
        mockMvc.perform(get("/api/farmer/stage7/orders/" + orderId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerB.token()))
                .andExpect(status().isForbidden());

        // 4. Preparation: invalid over-quantity rejected -> valid READY_FOR_PICKUP
        mockMvc.perform(put("/api/farmer/stage7/orders/" + orderId + "/preparation")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerA.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "preparedQuantity": 50,
                                  "preparationStatus": "READY"
                                }
                                """))
                .andExpect(status().isBadRequest());

        mockMvc.perform(put("/api/farmer/stage7/orders/" + orderId + "/preparation")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerA.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "preparedQuantity": 20,
                                  "qualityGradeConfirmed": "A",
                                  "packagingNotes": "40 bags x 50kg",
                                  "preparationStatus": "READY",
                                  "remarks": "Sorted and weighed"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("READY_FOR_PICKUP"))
                .andExpect(jsonPath("$.preparation.preparedQuantity").value(20));

        // 5. Pickup scheduling & delivery milestones
        mockMvc.perform(put("/api/farmer/stage7/orders/" + orderId + "/pickup")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerA.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "plannedPickupAt": "%s",
                                  "pickupWindow": "08:00 AM - 11:00 AM",
                                  "collectionCentre": "Lasalgaon Gate",
                                  "carrierName": "Sahyadri Transport",
                                  "vehicleNumber": "MH-15-AB-1234"
                                }
                                """.formatted(Instant.now().plus(1, ChronoUnit.DAYS).toString())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PICKUP_SCHEDULED"))
                .andExpect(jsonPath("$.shipment.shipmentStatus").value("PICKUP_SCHEDULED"));

        // Invalid status jump (PICKUP_SCHEDULED -> COMPLETED) denied
        mockMvc.perform(patch("/api/farmer/stage7/orders/" + orderId + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerA.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nextStatus\":\"COMPLETED\"}"))
                .andExpect(status().isConflict());

        // Farmer records DELIVERED milestone -> Buyer sees same order status -> Buyer confirms receipt -> COMPLETED
        mockMvc.perform(post("/api/farmer/stage7/orders/" + orderId + "/milestones")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerA.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "eventType": "DELIVERED",
                                  "locationText": "Nashik Retail Hub",
                                  "deliveredQuantity": 20,
                                  "deliveryRemarks": "Delivered intact"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DELIVERED"));

        mockMvc.perform(post("/api/buyer/stage7/orders/" + orderId + "/confirm-delivery")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyer.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "deliveredQuantity": 20,
                                  "deliveryRemarks": "All 40 bags received in Grade A condition"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.shipment.receiverConfirmedAt").isNotEmpty());

        // 6. Order issue: Farmer reports issue -> cannot self-resolve (403) -> Buyer proposes resolution
        MvcResult issueRes = mockMvc.perform(post("/api/farmer/stage7/orders/" + orderId + "/issues")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerA.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "category": "PICKUP_DELAY",
                                  "description": "Carrier arrived 2 hours late at farm gate"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("SUBMITTED"))
                .andReturn();
        long issueId = objectMapper.readTree(issueRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(patch("/api/farmer/stage7/issues/" + issueId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerA.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"RESOLVED\",\"resolutionRemarks\":\"Self-resolved\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/buyer/stage7/issues/" + issueId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyer.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"RESOLUTION_PROPOSED\",\"resolutionRemarks\":\"Noted carrier delay with logistics partner\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RESOLUTION_PROPOSED"));

        // 7. Expired offer cannot be accepted
        BuyerOffer expOffer = new BuyerOffer();
        expOffer.setBuyer(buyer.buyer());
        expOffer.setFarmer(farmerA.farmer());
        expOffer.setSupplyListing(supply);
        expOffer.setInitiatedBy("BUYER");
        expOffer.setOfferedQuantity(new BigDecimal("5"));
        expOffer.setCurrentProposedQuantity(new BigDecimal("5"));
        expOffer.setUnit(QuantityUnit.QUINTAL);
        expOffer.setOriginalAskingPrice(new BigDecimal("2500"));
        expOffer.setOfferedPricePerUnit(new BigDecimal("2400"));
        expOffer.setCurrentProposedPrice(new BigDecimal("2400"));
        expOffer.setExpiresAt(Instant.now().minus(1, ChronoUnit.HOURS));
        expOffer.setStatus(OfferStatus.PENDING);
        expOffer.setBuyerAcceptedAt(Instant.now().minus(2, ChronoUnit.HOURS));
        expOffer = offerRepository.save(expOffer);

        mockMvc.perform(post("/api/farmer/stage7/offers/" + expOffer.getId() + "/accept")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerA.token()))
                .andExpect(status().isConflict());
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
        b.setRegisteredLocation("Nashik, Maharashtra");
        b.setDeliveryLocation("Nashik Retail Hub");
        b.setVerificationStatus(VerificationStatus.VERIFIED);
        b.setProfilePublic(true);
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
