package com.kisannexus.farmers;

import com.kisannexus.buyers.Buyer;
import com.kisannexus.buyers.BuyerRepository;
import com.kisannexus.common.enums.*;
import com.kisannexus.common.i18n.LanguageSupport;
import com.kisannexus.matching.Match;
import com.kisannexus.matching.MatchRepository;
import com.kisannexus.notifications.Notification;
import com.kisannexus.notifications.NotificationRepository;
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
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class FarmerPortalStage3IntegrationTest {

    @Autowired private WebApplicationContext context;
    private MockMvc mockMvc;

    @BeforeEach
    void setupMockMvc() {
        this.mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }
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
    @Autowired private NotificationRepository notificationRepository;
    @Autowired private JwtService jwtService;
    @Autowired private AuthorityResolver authorityResolver;

    @Test
    void dashboardAndIntelligenceEnforceIsolationAndComputeAuthenticData() throws Exception {
        Product tomato = createProduct("Tomato-" + System.nanoTime(), "Vegetables");
        Product onion = createProduct("Onion-" + System.nanoTime(), "Vegetables");

        FarmerFixture farmerA = createFarmer("Asha Patil", "+919111111111", "Solapur");
        FarmerFixture farmerB = createFarmer("Vijay Shinde", "+919222222222", "Nashik");
        Buyer buyer = createBuyer("Pune Fresh Mart", "+919333333333");

        SupplyListing aTomato = new SupplyListing();
        aTomato.setFarmer(farmerA.farmer());
        aTomato.setProduct(tomato);
        aTomato.setQuantityAvailable(new BigDecimal("500.000"));
        aTomato.setQuantityReserved(new BigDecimal("100.000"));
        aTomato.setUnit(QuantityUnit.KG);
        aTomato.setExpectedPricePerUnit(new BigDecimal("24.00"));
        aTomato.setQuality(QualityGrade.A);
        aTomato.setLocation("Solapur");
        aTomato.setAvailableFrom(LocalDate.now());
        aTomato.setAvailableUntil(LocalDate.now().plusDays(10));
        aTomato.setStatus(SupplyStatus.AVAILABLE);
        aTomato = supplyRepository.save(aTomato);

        SupplyListing aExpiredOnion = new SupplyListing();
        aExpiredOnion.setFarmer(farmerA.farmer());
        aExpiredOnion.setProduct(onion);
        aExpiredOnion.setQuantityAvailable(new BigDecimal("200.000"));
        aExpiredOnion.setQuantityReserved(BigDecimal.ZERO);
        aExpiredOnion.setUnit(QuantityUnit.KG);
        aExpiredOnion.setExpectedPricePerUnit(new BigDecimal("20.00"));
        aExpiredOnion.setQuality(QualityGrade.B);
        aExpiredOnion.setLocation("Solapur");
        aExpiredOnion.setAvailableFrom(LocalDate.now().minusDays(15));
        aExpiredOnion.setAvailableUntil(LocalDate.now().minusDays(2));
        aExpiredOnion.setStatus(SupplyStatus.AVAILABLE);
        supplyRepository.save(aExpiredOnion);

        BuyerRequirement req = new BuyerRequirement();
        req.setBuyer(buyer);
        req.setProduct(tomato);
        req.setRequestedQuantity(new BigDecimal("600.000"));
        req.setUnit(QuantityUnit.KG);
        req.setTargetPricePerUnit(new BigDecimal("26.00"));
        req.setMinQuality(QualityGrade.A);
        req.setDeliveryLocation("Pune");
        req.setRequiredBy(LocalDate.now().plusDays(5));
        req.setStatus(RequirementStatus.OPEN);
        req = requirementRepository.save(req);

        Match match = new Match();
        match.setRequirement(req);
        match.setSupplyListing(aTomato);
        match.setMatchedQuantity(new BigDecimal("400.000"));
        match.setUnit(QuantityUnit.KG);
        match.setScore(new BigDecimal("91.50"));
        match.setMatchStatus(MatchStatus.SUGGESTED);
        match.setExplanation("Strong quality and location fit");
        matchRepository.save(match);

        createOrderItem(buyer, tomato, aTomato, "ORD-S3-DEL", OrderStatus.DELIVERED,
                new BigDecimal("100.000"), new BigDecimal("30.00"));
        createOrderItem(buyer, tomato, aTomato, "ORD-S3-CONF", OrderStatus.CONFIRMED,
                new BigDecimal("50.000"), new BigDecimal("25.00"));
        createOrderItem(buyer, tomato, aTomato, "ORD-S3-PEND", OrderStatus.PENDING,
                new BigDecimal("80.000"), new BigDecimal("24.00"));
        createOrderItem(buyer, tomato, aTomato, "ORD-S3-CANC", OrderStatus.CANCELLED,
                new BigDecimal("90.000"), new BigDecimal("22.00"));

        Notification notifA = new Notification();
        notifA.setUser(farmerA.user());
        notifA.setChannel(NotificationChannel.IN_APP);
        notifA.setNotificationType("ORDER_UPDATE");
        notifA.setTitle("Order Delivered");
        notifA.setBody("ORD-S3-DEL has been delivered.");
        notifA = notificationRepository.save(notifA);

        String tokenA = accessToken(farmerA.user().getId(), farmerA.farmer().getRoleAccount().getId(), UserRole.FARMER);
        String tokenB = accessToken(farmerB.user().getId(), farmerB.farmer().getRoleAccount().getId(), UserRole.FARMER);
        String tokenBuyer = accessToken(buyer.getRoleAccount().getUser().getId(), buyer.getRoleAccount().getId(), UserRole.BUYER);

        // 1. Unauthenticated -> 401
        mockMvc.perform(get("/api/farmer/dashboard"))
                .andExpect(status().isUnauthorized());

        // 2. Non-farmer -> 403
        mockMvc.perform(get("/api/farmer/intelligence")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenBuyer))
                .andExpect(status().isForbidden());

        // 3. Farmer A dashboard metrics & timeline
        mockMvc.perform(get("/api/farmer/dashboard")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.farmer.fullName").value("Asha Patil"))
                .andExpect(jsonPath("$.kpis.activeSupplyKg").value(400.0))
                .andExpect(jsonPath("$.kpis.activeListingsCount").value(1))
                .andExpect(jsonPath("$.kpis.pendingOrdersCount").value(1))
                .andExpect(jsonPath("$.kpis.totalOrdersCount").value(4))
                .andExpect(jsonPath("$.kpis.deliveredQuantityKg").value(100.0))
                .andExpect(jsonPath("$.kpis.realizedEarnings").value(3000.0))
                .andExpect(jsonPath("$.kpis.pendingReceivables").value(1250.0))
                .andExpect(jsonPath("$.kpis.confirmedOrderValue").value(4250.0))
                .andExpect(jsonPath("$.supplySummary.expiredListings").value(1))
                .andExpect(jsonPath("$.matches", hasSize(1)))
                .andExpect(jsonPath("$.orders", hasSize(4)))
                .andExpect(jsonPath("$.recentActivity", not(empty())));

        // 4. Farmer A intelligence analytics
        mockMvc.perform(get("/api/farmer/intelligence")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.externalMarketPriceConnected").value(false))
                .andExpect(jsonPath("$.alerts.expiredListingsCount").value(1))
                .andExpect(jsonPath("$.alerts.pendingOrdersCount").value(1))
                .andExpect(jsonPath("$.recommendations[*].ruleCode",
                        hasItems("EXPIRED_LISTING", "MISSING_PHOTOS", "MATCHING_BUYER_REQUIREMENT")))
                .andExpect(jsonPath("$.buyerDemand", hasSize(1)))
                .andExpect(jsonPath("$.priceInsights", not(empty())));

        // 5. Farmer B gets strictly isolated empty state (zero leaks from Farmer A)
        mockMvc.perform(get("/api/farmer/dashboard")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.farmer.fullName").value("Vijay Shinde"))
                .andExpect(jsonPath("$.kpis.activeSupplyKg").value(0.0))
                .andExpect(jsonPath("$.kpis.pendingOrdersCount").value(0))
                .andExpect(jsonPath("$.kpis.realizedEarnings").value(0.0))
                .andExpect(jsonPath("$.supplies", hasSize(0)))
                .andExpect(jsonPath("$.orders", hasSize(0)))
                .andExpect(jsonPath("$.matches", hasSize(0)));

        // 6. Notification read isolation & read-all
        mockMvc.perform(post("/api/notifications/" + notifA.getId() + "/read")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenB))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/notifications")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unreadCount").value(1));

        mockMvc.perform(post("/api/notifications/read-all")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.updatedCount").value(1));
    }

    private String accessToken(Long userId, Long roleAccountId, UserRole role) {
        return jwtService.generateAccessToken(
                userId,
                roleAccountId,
                role.name(),
                0L,
                authorityResolver.resolveAuthorities(role.name())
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

    private FarmerFixture createFarmer(String name, String mobile, String location) {
        User u = new User();
        u.setFullName(name);
        u.setMobileNumber(mobile);
        u.setPasswordHash("encoded-hash");
        u.setMobileVerified(true);
        u.setIdentityStatus(IdentityStatus.ACTIVE);
        u = userRepository.save(u);

        RoleAccount ra = new RoleAccount();
        ra.setUser(u);
        ra.setRole(UserRole.FARMER);
        ra.setRoleStatus(RoleStatus.ACTIVE);
        ra = roleAccountRepository.save(ra);

        Farmer f = new Farmer();
        f.setRoleAccount(ra);
        f.setFarmLocation(location);
        f.setVerificationStatus(VerificationStatus.PENDING);
        f = farmerRepository.save(f);
        return new FarmerFixture(u, f);
    }

    private Buyer createBuyer(String name, String mobile) {
        User u = new User();
        u.setFullName(name);
        u.setMobileNumber(mobile);
        u.setPasswordHash("encoded-hash");
        u.setMobileVerified(true);
        u.setIdentityStatus(IdentityStatus.ACTIVE);
        u = userRepository.save(u);

        RoleAccount ra = new RoleAccount();
        ra.setUser(u);
        ra.setRole(UserRole.BUYER);
        ra.setRoleStatus(RoleStatus.ACTIVE);
        ra = roleAccountRepository.save(ra);

        Buyer b = new Buyer();
        b.setRoleAccount(ra);
        b.setName(name);
        b.setOrganizationName(name);
        b.setDeliveryLocation("Pune");
        return buyerRepository.save(b);
    }

    private void createOrderItem(
            Buyer buyer,
            Product product,
            SupplyListing listing,
            String orderNumber,
            OrderStatus status,
            BigDecimal qty,
            BigDecimal unitPrice
    ) {
        Order order = new Order();
        order.setBuyer(buyer);
        order.setOrderNumber(orderNumber + "-" + System.nanoTime());
        order.setStatus(status);
        order.setDeliveryAddressSnapshot("Pune");
        BigDecimal total = qty.multiply(unitPrice);
        order.setSubtotal(total);
        order.setTotalAmount(total);
        order.setPlacedAt(Instant.now());
        if (status == OrderStatus.DELIVERED) {
            order.setDeliveredAt(Instant.now());
        }
        order = orderRepository.save(order);

        OrderItem item = new OrderItem();
        item.setOrder(order);
        item.setProduct(product);
        item.setSupplyListing(listing);
        item.setProductNameSnapshot(product.getName());
        item.setQualityGradeSnapshot(QualityGrade.A);
        item.setQuantity(qty);
        item.setUnit(QuantityUnit.KG);
        item.setUnitPrice(unitPrice);
        item.setLineTotal(total);
        orderItemRepository.save(item);
    }

    private record FarmerFixture(User user, Farmer farmer) {
    }
}
