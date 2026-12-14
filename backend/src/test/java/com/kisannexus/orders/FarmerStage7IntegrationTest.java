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
    @Autowired private OrderRepository orderRepository;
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
        supply.setVerificationStatus(com.kisannexus.common.enums.SupplyEvidenceStatus.EVIDENCE_ACCEPTED);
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

    @Test
    void buyerCancellationIsOwnerScopedAndReleasesSupplyAfterSupplierConfirmation() throws Exception {
        FarmerFixture farmer = createFarmer("Farmer S7 Cancellation", "+919850000301");
        BuyerFixture buyer = createBuyer("Buyer S7 Cancellation", "+919850000302", "buyer.cancel@example.com");
        BuyerFixture otherBuyer = createBuyer("Other Buyer S7", "+919850000303", "buyer.other@example.com");

        Product product = new Product();
        product.setName("S7-Cancellation-" + System.nanoTime());
        product.setCategory("Grains");
        product.setBaseUnit(QuantityUnit.QUINTAL);
        product.setActive(true);
        product = productRepository.save(product);

        SupplyListing supply = new SupplyListing();
        supply.setFarmer(farmer.farmer());
        supply.setProduct(product);
        supply.setCropVariety("Lokwan");
        supply.setQuantityAvailable(new BigDecimal("20.000"));
        supply.setQuantityReserved(new BigDecimal("8.000"));
        supply.setUnit(QuantityUnit.QUINTAL);
        supply.setExpectedPricePerUnit(new BigDecimal("2500.00"));
        supply.setCurrency("INR");
        supply.setQuality(QualityGrade.A);
        supply.setLocation("Nashik, Maharashtra");
        supply.setAvailableFrom(LocalDate.now());
        supply.setAvailableUntil(LocalDate.now().plusDays(15));
        supply.setStatus(SupplyStatus.PARTIALLY_ALLOCATED);
        supply = supplyRepository.save(supply);

        Order pendingOrder = createStage7Order(buyer.buyer(), supply, new BigDecimal("5.000"), OrderStatus.PENDING);
        Order confirmedOrder = createStage7Order(buyer.buyer(), supply, new BigDecimal("3.000"), OrderStatus.CONFIRMED);

        mockMvc.perform(post("/api/buyer/stage7/orders/" + pendingOrder.getId() + "/cancel")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + otherBuyer.token()))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/buyer/stage7/orders/" + pendingOrder.getId() + "/cancel")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyer.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        SupplyListing afterImmediateCancellation = supplyRepository.findById(supply.getId()).orElseThrow();
        assertEquals(0, afterImmediateCancellation.getQuantityReserved().compareTo(new BigDecimal("3.000")));
        assertEquals(SupplyStatus.PARTIALLY_ALLOCATED, afterImmediateCancellation.getStatus());

        mockMvc.perform(post("/api/buyer/stage7/orders/" + confirmedOrder.getId() + "/cancel")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyer.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLATION_REQUESTED"));

        SupplyListing whileCancellationPending = supplyRepository.findById(supply.getId()).orElseThrow();
        assertEquals(0, whileCancellationPending.getQuantityReserved().compareTo(new BigDecimal("3.000")));

        mockMvc.perform(patch("/api/farmer/stage7/orders/" + confirmedOrder.getId() + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmer.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nextStatus\":\"CANCELLED\",\"note\":\"Cancellation approved\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        SupplyListing afterApprovedCancellation = supplyRepository.findById(supply.getId()).orElseThrow();
        assertEquals(0, afterApprovedCancellation.getQuantityReserved().compareTo(BigDecimal.ZERO));
        assertEquals(SupplyStatus.AVAILABLE, afterApprovedCancellation.getStatus());
        assertTrue(notificationRepository.findByUserIdOrderByCreatedAtDesc(farmer.user().getId())
                .stream().anyMatch(n -> "ORDER_CANCELLED".equals(n.getNotificationType())));
        assertTrue(notificationRepository.findByUserIdOrderByCreatedAtDesc(buyer.user().getId())
                .stream().anyMatch(n -> "ORDER_CANCELLED".equals(n.getNotificationType())));
    }

    @Test
    void buyerPickupIsOnlyARequestAndBuyerResponseDoesNotExposeSupplierOrigin() throws Exception {
        FarmerFixture farmer = createFarmer("Farmer S7 Pickup", "+919850000401");
        BuyerFixture buyer = createBuyer("Buyer S7 Pickup", "+919850000402", "buyer.pickup@example.com");
        BuyerFixture otherBuyer = createBuyer("Other Buyer S7 Pickup", "+919850000403", "buyer.pickup.other@example.com");

        Product product = new Product();
        product.setName("S7-Pickup-" + System.nanoTime());
        product.setCategory("Grains");
        product.setBaseUnit(QuantityUnit.QUINTAL);
        product.setActive(true);
        product = productRepository.save(product);

        SupplyListing supply = new SupplyListing();
        supply.setFarmer(farmer.farmer());
        supply.setProduct(product);
        supply.setQuantityAvailable(new BigDecimal("20.000"));
        supply.setQuantityReserved(BigDecimal.ZERO);
        supply.setUnit(QuantityUnit.QUINTAL);
        supply.setExpectedPricePerUnit(new BigDecimal("2500.00"));
        supply.setCurrency("INR");
        supply.setQuality(QualityGrade.A);
        supply.setLocation("Nashik, Maharashtra");
        supply.setAvailableFrom(LocalDate.now());
        supply.setAvailableUntil(LocalDate.now().plusDays(15));
        supply.setStatus(SupplyStatus.AVAILABLE);
        supply.setVerificationStatus(com.kisannexus.common.enums.SupplyEvidenceStatus.EVIDENCE_ACCEPTED);
        supply = supplyRepository.save(supply);

        Order order = createStage7Order(buyer.buyer(), supply, new BigDecimal("5.000"), OrderStatus.CONFIRMED);
        String request = """
                {
                  "plannedPickupAt":"%s",
                  "pickupWindow":"09:00 AM - 12:00 PM",
                  "collectionCentre":"Exact farm pickup point",
                  "pickupInstructions":"Meet at the private farm entrance"
                }
                """.formatted(Instant.now().plus(2, ChronoUnit.DAYS));

        mockMvc.perform(post("/api/buyer/stage9/orders/" + order.getId() + "/pickup")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + otherBuyer.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/buyer/stage9/orders/" + order.getId() + "/pickup")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyer.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.shipment.pickupStatus").value("REQUESTED"))
                .andExpect(jsonPath("$.shipment.trackingReference").value(nullValue()))
                .andExpect(jsonPath("$.shipment.origin").value(nullValue()))
                .andExpect(jsonPath("$.shipment.pickupInstructions").value(nullValue()));

        mockMvc.perform(post("/api/buyer/stage9/orders/" + order.getId() + "/pickup/cancel")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyer.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.shipment.pickupStatus").value("CANCELLED"));
    }

    @Test
    void orderLevelDeliveryConfirmationRejectsMultipleOrderItems() throws Exception {
        FarmerFixture farmer = createFarmer("Farmer S7 Mixed Units", "+919850000501");
        BuyerFixture buyer = createBuyer("Buyer S7 Mixed Units", "+919850000502", "buyer.mixed@example.com");

        Product product = new Product();
        product.setName("S7-Mixed-Units-" + System.nanoTime());
        product.setCategory("Grains");
        product.setBaseUnit(QuantityUnit.QUINTAL);
        product.setActive(true);
        product = productRepository.save(product);

        SupplyListing supply = new SupplyListing();
        supply.setFarmer(farmer.farmer());
        supply.setProduct(product);
        supply.setQuantityAvailable(new BigDecimal("20.000"));
        supply.setQuantityReserved(BigDecimal.ZERO);
        supply.setUnit(QuantityUnit.QUINTAL);
        supply.setExpectedPricePerUnit(new BigDecimal("2500.00"));
        supply.setCurrency("INR");
        supply.setQuality(QualityGrade.A);
        supply.setLocation("Nashik, Maharashtra");
        supply.setAvailableFrom(LocalDate.now());
        supply.setAvailableUntil(LocalDate.now().plusDays(15));
        supply.setStatus(SupplyStatus.AVAILABLE);
        supply.setVerificationStatus(com.kisannexus.common.enums.SupplyEvidenceStatus.EVIDENCE_ACCEPTED);
        supply = supplyRepository.save(supply);

        Order order = createStage7Order(buyer.buyer(), supply, new BigDecimal("5.000"), OrderStatus.DELIVERED);
        OrderItem secondItem = new OrderItem();
        secondItem.setOrder(order);
        secondItem.setProduct(product);
        secondItem.setSupplyListing(supply);
        secondItem.setProductNameSnapshot("Mixed unit item");
        secondItem.setQualityGradeSnapshot(QualityGrade.A);
        secondItem.setQuantity(new BigDecimal("10.000"));
        secondItem.setUnit(QuantityUnit.KG);
        secondItem.setUnitPrice(new BigDecimal("10.00"));
        secondItem.setLineTotal(new BigDecimal("100.00"));
        order.getItems().add(secondItem);
        order = orderRepository.save(order);

        mockMvc.perform(post("/api/buyer/stage7/orders/" + order.getId() + "/confirm-delivery")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyer.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"deliveredQuantity":15}
                                """))
                .andExpect(status().isConflict());
    }

    @Test
    void buyerReceiptVerificationIsOwnerScopedAndEnforcesPerItemQuantityArithmetic() throws Exception {
        FarmerFixture farmer = createFarmer("Farmer S7 Receipt", "+919850000601");
        BuyerFixture buyer = createBuyer("Buyer S7 Receipt", "+919850000602", "buyer.receipt@example.com");
        BuyerFixture otherBuyer = createBuyer("Other Buyer S7 Receipt", "+919850000603", "buyer.receipt.other@example.com");

        Product product = new Product();
        product.setName("S7-Receipt-" + System.nanoTime());
        product.setCategory("Grains");
        product.setBaseUnit(QuantityUnit.QUINTAL);
        product.setActive(true);
        product = productRepository.save(product);

        SupplyListing supply = new SupplyListing();
        supply.setFarmer(farmer.farmer());
        supply.setProduct(product);
        supply.setQuantityAvailable(new BigDecimal("20.000"));
        supply.setQuantityReserved(BigDecimal.ZERO);
        supply.setUnit(QuantityUnit.QUINTAL);
        supply.setExpectedPricePerUnit(new BigDecimal("2500.00"));
        supply.setCurrency("INR");
        supply.setQuality(QualityGrade.A);
        supply.setLocation("Nashik, Maharashtra");
        supply.setAvailableFrom(LocalDate.now());
        supply.setAvailableUntil(LocalDate.now().plusDays(15));
        supply.setStatus(SupplyStatus.AVAILABLE);
        supply.setVerificationStatus(com.kisannexus.common.enums.SupplyEvidenceStatus.EVIDENCE_ACCEPTED);
        supply = supplyRepository.save(supply);

        Order order = createStage7Order(buyer.buyer(), supply, new BigDecimal("5.000"), OrderStatus.IN_TRANSIT);
        long itemId = order.getItems().get(0).getId();
        String invalidReceipt = """
                {
                  "orderItemId":%d,
                  "receivedQuantity":5,
                  "acceptedQuantity":4,
                  "rejectedQuantity":0.5
                }
                """.formatted(itemId);
        String validReceipt = """
                {
                  "orderItemId":%d,
                  "receivedQuantity":5,
                  "acceptedQuantity":4.5,
                  "rejectedQuantity":0.5
                }
                """.formatted(itemId);

        mockMvc.perform(post("/api/buyer/stage9/orders/" + order.getId() + "/quantity-verifications")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + otherBuyer.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validReceipt))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/buyer/stage9/orders/" + order.getId() + "/quantity-verifications")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyer.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidReceipt))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/buyer/stage9/orders/" + order.getId() + "/quantity-verifications")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyer.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validReceipt))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.source").value("BUYER_REPORTED"))
                .andExpect(jsonPath("$.unit").value("QUINTAL"))
                .andExpect(jsonPath("$.receivedQuantity").value(5));
    }

    private Order createStage7Order(
            Buyer buyer,
            SupplyListing supply,
            BigDecimal quantity,
            OrderStatus status
    ) {
        BigDecimal unitPrice = new BigDecimal("2500.00");
        BigDecimal total = unitPrice.multiply(quantity);
        Order order = new Order();
        order.setBuyer(buyer);
        order.setOrderNumber("ORD-S7-CANCEL-" + System.nanoTime());
        order.setSubtotal(total);
        order.setLogisticsFee(BigDecimal.ZERO);
        order.setTotalAmount(total);
        order.setCurrency("INR");
        order.setStatus(status);
        order.setDeliveryAddressSnapshot("Nashik Retail Hub");

        OrderItem item = new OrderItem();
        item.setOrder(order);
        item.setProduct(supply.getProduct());
        item.setSupplyListing(supply);
        item.setProductNameSnapshot(supply.getProduct().getName());
        item.setQualityGradeSnapshot(QualityGrade.A);
        item.setQuantity(quantity);
        item.setUnit(supply.getUnit());
        item.setUnitPrice(unitPrice);
        item.setLineTotal(total);
        order.getItems().add(item);

        return orderRepository.save(order);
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
