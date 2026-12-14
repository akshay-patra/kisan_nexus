package com.kisannexus.authorization;

import com.kisannexus.buyers.Buyer;
import com.kisannexus.buyers.BuyerRepository;
import com.kisannexus.common.enums.*;
import com.kisannexus.farmers.Farmer;
import com.kisannexus.farmers.FarmerRepository;
import com.kisannexus.logistics.Shipment;
import com.kisannexus.logistics.ShipmentRepository;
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
import java.time.Instant;
import java.time.LocalDate;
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
class Mvp2TransactionWorkflowIntegrationTest {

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
    @Autowired private ShipmentRepository shipmentRepository;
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
    void adminSupplyReadImageAndVerificationWorkflowEnforcesRbacAndPublishesListing() throws Exception {
        FarmerActor farmer = createFarmerActor("MVP2 Admin Queue Farmer");
        BuyerActor buyer = createBuyerActor("MVP2 Admin Queue Buyer");
        AdminActor admin = createAdminActor("MVP2 Admin");
        Product product = createProduct("Mango-" + System.nanoTime(), "Fruits");

        MvcResult createRes = mockMvc.perform(post("/api/farmer/supply-portal")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmer.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "productId": %d,
                                  "quantityAvailable": 150,
                                  "unit": "KG",
                                  "expectedPricePerUnit": 120,
                                  "quality": "A",
                                  "location": "Ratnagiri",
                                  "saveAsDraft": false
                                }
                                """.formatted(product.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING_VERIFICATION"))
                .andReturn();
        long listingId = objectMapper.readTree(createRes.getResponse().getContentAsString()).get("id").asLong();

        MvcResult sessRes = mockMvc.perform(post("/api/farmer/supply-portal/capture-sessions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmer.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"supplyListingId\":" + listingId + "}"))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode sessJson = objectMapper.readTree(sessRes.getResponse().getContentAsString());

        byte[] jpegBytes = new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0x00, 0x10, 0x4A, 0x46, 0x49, 0x46};
        MockMultipartFile photo = new MockMultipartFile("files", "crate.jpg", "image/jpeg", jpegBytes);

        MvcResult evRes = mockMvc.perform(multipart("/api/farmer/supply-portal/" + listingId + "/evidence")
                        .file(photo)
                        .param("sessionToken", sessJson.get("sessionToken").asString())
                        .param("challengeNonce", sessJson.get("challengeNonce").asString())
                        .param("evidenceSource", "CAMERA_CAPTURE")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmer.token()))
                .andExpect(status().isCreated())
                .andReturn();
        long imageId = objectMapper.readTree(evRes.getResponse().getContentAsString())
                .path("supply").path("images").get(0).get("id").asLong();

        // Non-admin roles are forbidden from Admin supply endpoints
        mockMvc.perform(get("/api/admin/supply").header(HttpHeaders.AUTHORIZATION, "Bearer " + farmer.token()))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/supply/" + listingId).header(HttpHeaders.AUTHORIZATION, "Bearer " + buyer.token()))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/supply/" + listingId + "/images/" + imageId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyer.token()))
                .andExpect(status().isForbidden());

        // Admin reads queue, detail, image binary, and verifies
        mockMvc.perform(get("/api/admin/supply")
                        .param("status", "PENDING_VERIFICATION")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == " + listingId + ")]", hasSize(1)));

        mockMvc.perform(get("/api/admin/supply/" + listingId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(listingId))
                .andExpect(jsonPath("$.images", hasSize(1)));

        mockMvc.perform(get("/api/admin/supply/" + listingId + "/images/" + imageId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin.token()))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")))
                .andExpect(content().contentTypeCompatibleWith(MediaType.IMAGE_JPEG))
                .andExpect(content().bytes(jpegBytes));

        mockMvc.perform(patch("/api/admin/supply/" + listingId + "/verify")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "verificationStatus": "EVIDENCE_ACCEPTED",
                                  "inspectionStatus": "PASSED",
                                  "gradeObserved": "A",
                                  "remarks": "Fresh Alphonso crates verified"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("AVAILABLE"));

        mockMvc.perform(get("/api/buyer/marketplace/supplies")
                        .param("q", product.getName())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyer.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void proofMimeExtensionsTrackingReferenceAndRequirementFulfillmentSyncWorkEndToEnd() throws Exception {
        FarmerActor farmer = createFarmerActor("MVP2 Proof Farmer");
        BuyerActor buyer = createBuyerActor("MVP2 Proof Buyer");
        Product product = createProduct("Onion-MVP2-" + System.nanoTime(), "Vegetables");

        SupplyListing supply1 = createVerifiedSupply(farmer.farmer(), product, new BigDecimal("100.000"), "30.00");
        SupplyListing supply2 = createVerifiedSupply(farmer.farmer(), product, new BigDecimal("100.000"), "31.00");

        BuyerRequirement req = new BuyerRequirement();
        req.setBuyer(buyer.buyer());
        req.setProduct(product);
        req.setRequestedQuantity(new BigDecimal("100.000"));
        req.setUnit(QuantityUnit.KG);
        req.setMinQuality(QualityGrade.A);
        req.setRequiredBy(LocalDate.now().plusDays(10));
        req.setStatus(RequirementStatus.OPEN);
        req = requirementRepository.save(req);

        // Offer 1 (40 KG) -> accepted -> requirement becomes PARTIALLY_FULFILLED
        long order1Id = createAcceptedOrder(buyer, farmer, supply1, req, 40, "30");
        assertEquals(RequirementStatus.PARTIALLY_FULFILLED,
                requirementRepository.findById(req.getId()).orElseThrow().getStatus());

        // Tracking reference populated automatically
        Shipment ship1 = shipmentRepository.findByOrderId(order1Id).stream().findFirst().orElseThrow();
        assertNotNull(ship1.getTrackingReference());
        assertTrue(ship1.getTrackingReference().startsWith("TRK-KN-"));

        // Offer 2 (60 KG) -> accepted -> requirement becomes FULFILLED
        long order2Id = createAcceptedOrder(buyer, farmer, supply2, req, 60, "31");
        assertEquals(RequirementStatus.FULFILLED,
                requirementRepository.findById(req.getId()).orElseThrow().getStatus());

        // Cancel order 2 -> shipment cancelled AND requirement drops back to PARTIALLY_FULFILLED
        mockMvc.perform(patch("/api/farmer/stage7/orders/" + order2Id + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmer.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nextStatus\":\"CANCELLED\",\"note\":\"Cancelled second lot\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        Shipment cancelledShip = shipmentRepository.findByOrderId(order2Id).stream().findFirst().orElseThrow();
        assertEquals(ShipmentStatus.CANCELLED, cancelledShip.getShipmentStatus());
        assertEquals(PickupStatus.CANCELLED, cancelledShip.getPickupStatus());
        assertEquals(RequirementStatus.PARTIALLY_FULFILLED,
                requirementRepository.findById(req.getId()).orElseThrow().getStatus());

        // Pending order buyerCancelOrder also cancels shipment cleanly
        Order pendingOrder = new Order();
        pendingOrder.setBuyer(buyer.buyer());
        pendingOrder.setOrderNumber("KN-PENDING-" + System.nanoTime());
        pendingOrder.setStatus(OrderStatus.PENDING);
        pendingOrder.setSubtotal(new BigDecimal("100.00"));
        pendingOrder.setLogisticsFee(BigDecimal.ZERO);
        pendingOrder.setTotalAmount(new BigDecimal("100.00"));
        pendingOrder.setDeliveryAddressSnapshot("Buyer Dock");
        pendingOrder = orderRepository.save(pendingOrder);
        Shipment pendingShip = new Shipment();
        pendingShip.setOrder(pendingOrder);
        pendingShip.setOrigin("Pune");
        pendingShip.setDestination("Mumbai");
        pendingShip.setShipmentStatus(ShipmentStatus.PLANNED);
        shipmentRepository.save(pendingShip);

        mockMvc.perform(post("/api/buyer/stage7/orders/" + pendingOrder.getId() + "/cancel")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyer.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
        assertEquals(ShipmentStatus.CANCELLED,
                shipmentRepository.findByOrderId(pendingOrder.getId()).stream().findFirst().orElseThrow().getShipmentStatus());

        // Order 1 progresses to PICKED_UP -> IN_TRANSIT: Buyer MUST NOT be able to confirm receipt while IN_TRANSIT
        for (String step : new String[]{"PREPARING", "READY_FOR_PICKUP", "PICKED_UP", "IN_TRANSIT"}) {
            mockMvc.perform(patch("/api/farmer/stage7/orders/" + order1Id + "/status")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmer.token())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"nextStatus\":\"" + step + "\"}"))
                    .andExpect(status().isOk());
        }

        mockMvc.perform(post("/api/buyer/stage7/orders/" + order1Id + "/confirm-delivery")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyer.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"deliveredQuantity\":40,\"deliveryRemarks\":\"Premature confirm while in transit\"}"))
                .andExpect(status().isConflict());

        // Now Farmer records DELIVERED milestone with JPEG proof -> proof endpoint serves .jpg (not .bin)

        byte[] jpgBytes = new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0};
        MockMultipartFile proofFile = new MockMultipartFile("proofFile", "pod.jpg", "image/jpeg", jpgBytes);
        mockMvc.perform(multipart("/api/farmer/stage7/orders/" + order1Id + "/milestones")
                        .file(proofFile)
                        .param("eventType", "DELIVERED")
                        .param("locationText", "Buyer Gate")
                        .param("description", "Handed over")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmer.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DELIVERED"));

        mockMvc.perform(get("/api/buyer/stage7/orders/" + order1Id + "/delivery-proof")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyer.token()))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("delivery-proof-" + order1Id + ".jpg")));

        // Buyer reports issue with PNG evidence -> PNG extension served -> Buyer cannot self-resolve -> Farmer resolves
        byte[] pngBytes = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A};
        MockMultipartFile issuePng = new MockMultipartFile("evidenceFile", "damage.png", "image/png", pngBytes);
        MvcResult issueRes = mockMvc.perform(multipart("/api/buyer/stage7/orders/" + order1Id + "/issues")
                        .file(issuePng)
                        .param("category", "DAMAGED_PRODUCE")
                        .param("description", "Two crates crushed")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyer.token()))
                .andExpect(status().isCreated())
                .andReturn();
        long issueId = objectMapper.readTree(issueRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(get("/api/buyer/stage7/issues/" + issueId + "/evidence")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyer.token()))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("issue-evidence-" + issueId + ".png")));

        mockMvc.perform(patch("/api/buyer/stage7/issues/" + issueId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyer.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"RESOLVED\",\"resolutionRemarks\":\"Self closing\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/farmer/stage7/issues/" + issueId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmer.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"RESOLVED\",\"resolutionRemarks\":\"Replacement crates credited\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RESOLVED"));

        // Buyer confirms delivery -> COMPLETED
        mockMvc.perform(post("/api/buyer/stage7/orders/" + order1Id + "/confirm-delivery")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyer.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"deliveredQuantity\":40,\"deliveryRemarks\":\"Received in full\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));
    }

    @Test
    void multiItemOrderSupportsDeliveryConfirmationAcrossCompatibleUnits() throws Exception {
        FarmerActor farmer = createFarmerActor("MVP2 MultiItem Farmer");
        BuyerActor buyer = createBuyerActor("MVP2 MultiItem Buyer");
        Product p1 = createProduct("Potato-" + System.nanoTime(), "Vegetables");
        Product p2 = createProduct("Tomato-" + System.nanoTime(), "Vegetables");

        SupplyListing s1 = createVerifiedSupply(farmer.farmer(), p1, new BigDecimal("50.000"), "20.00");
        SupplyListing s2 = createVerifiedSupply(farmer.farmer(), p2, new BigDecimal("50.000"), "30.00");

        Order order = new Order();
        order.setBuyer(buyer.buyer());
        order.setOrderNumber("KN-MULTI-" + System.nanoTime());
        order.setStatus(OrderStatus.DELIVERED);
        order.setSubtotal(new BigDecimal("1000.00"));
        order.setLogisticsFee(BigDecimal.ZERO);
        order.setTotalAmount(new BigDecimal("1000.00"));
        order.setDeliveryAddressSnapshot("Multi Item Hub");
        order = orderRepository.save(order);

        OrderItem i1 = new OrderItem();
        i1.setOrder(order);
        i1.setProduct(p1);
        i1.setSupplyListing(s1);
        i1.setProductNameSnapshot(p1.getName());
        i1.setQualityGradeSnapshot(QualityGrade.A);
        i1.setQuantity(new BigDecimal("20.000"));
        i1.setUnit(QuantityUnit.KG);
        i1.setUnitPrice(new BigDecimal("20.00"));
        i1.setLineTotal(new BigDecimal("400.00"));
        orderItemRepository.save(i1);
        order.getItems().add(i1);

        OrderItem i2 = new OrderItem();
        i2.setOrder(order);
        i2.setProduct(p2);
        i2.setSupplyListing(s2);
        i2.setProductNameSnapshot(p2.getName());
        i2.setQualityGradeSnapshot(QualityGrade.A);
        i2.setQuantity(new BigDecimal("20.000"));
        i2.setUnit(QuantityUnit.KG);
        i2.setUnitPrice(new BigDecimal("30.00"));
        i2.setLineTotal(new BigDecimal("600.00"));
        orderItemRepository.save(i2);
        order.getItems().add(i2);

        Shipment shipment = new Shipment();
        shipment.setOrder(order);
        shipment.setOrigin("Pune");
        shipment.setDestination("Multi Item Hub");
        shipment.setShipmentStatus(ShipmentStatus.DELIVERED);
        shipmentRepository.save(shipment);

        mockMvc.perform(post("/api/buyer/stage7/orders/" + order.getId() + "/confirm-delivery")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyer.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"deliveredQuantity\":40,\"deliveryRemarks\":\"All crates verified\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));
    }

    private long createAcceptedOrder(
            BuyerActor buyer,
            FarmerActor farmer,
            SupplyListing supply,
            BuyerRequirement req,
            int qty,
            String price
    ) throws Exception {
        MvcResult offerRes = mockMvc.perform(post("/api/buyer/stage7/offers")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyer.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "supplyListingId": %d,
                                  "requirementId": %d,
                                  "offeredQuantity": %d,
                                  "unit": "KG",
                                  "offeredPricePerUnit": %s
                                }
                                """.formatted(supply.getId(), req.getId(), qty, price)))
                .andExpect(status().isCreated())
                .andReturn();
        long offerId = objectMapper.readTree(offerRes.getResponse().getContentAsString()).get("offerId").asLong();

        MvcResult acceptRes = mockMvc.perform(post("/api/farmer/stage7/offers/" + offerId + "/accept")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmer.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"note\":\"Accepted\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONVERTED_TO_ORDER"))
                .andReturn();
        return objectMapper.readTree(acceptRes.getResponse().getContentAsString()).get("createdOrderId").asLong();
    }

    private Product createProduct(String name, String category) {
        Product p = new Product();
        p.setName(name);
        p.setCategory(category);
        p.setBaseUnit(QuantityUnit.KG);
        p.setActive(true);
        return productRepository.save(p);
    }

    private SupplyListing createVerifiedSupply(Farmer farmer, Product product, BigDecimal qty, String price) {
        SupplyListing s = new SupplyListing();
        s.setFarmer(farmer);
        s.setProduct(product);
        s.setQuantityAvailable(qty);
        s.setQuantityReserved(BigDecimal.ZERO);
        s.setUnit(QuantityUnit.KG);
        s.setExpectedPricePerUnit(new BigDecimal(price));
        s.setCurrency("INR");
        s.setQuality(QualityGrade.A);
        s.setLocation("Pune, MH");
        s.setAvailableFrom(LocalDate.now());
        s.setAvailableUntil(LocalDate.now().plusDays(15));
        s.setStatus(SupplyStatus.AVAILABLE);
        s.setVerificationStatus(SupplyEvidenceStatus.EVIDENCE_ACCEPTED);
        s.setInspectionStatus(InspectionStatus.PASSED);
        s.setVerifiedAt(Instant.now());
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
        b.setDeliveryLocation("Mumbai Hub");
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
