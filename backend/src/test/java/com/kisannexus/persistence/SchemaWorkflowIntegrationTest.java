package com.kisannexus.persistence;

import com.kisannexus.aggregation.Aggregation;
import com.kisannexus.aggregation.AggregationRepository;
import com.kisannexus.aggregation.AggregationService;
import com.kisannexus.authentication.AuthService;
import com.kisannexus.authentication.RegistrationService;
import com.kisannexus.authentication.dto.LoginRequest;
import com.kisannexus.authentication.dto.LoginResponse;
import com.kisannexus.authentication.dto.RegisterRequest;
import com.kisannexus.authentication.dto.RegistrationResponse;
import com.kisannexus.authentication.dto.SelectRoleRequest;
import com.kisannexus.authentication.otp.OtpPurpose;
import com.kisannexus.authentication.otp.OtpRepository;
import com.kisannexus.authentication.otp.OtpVerification;
import com.kisannexus.buyers.Buyer;
import com.kisannexus.buyers.BuyerRepository;
import com.kisannexus.common.enums.*;
import com.kisannexus.farmers.Farmer;
import com.kisannexus.farmers.FarmerRepository;
import com.kisannexus.fpos.Fpo;
import com.kisannexus.fpos.FpoMemberRepository;
import com.kisannexus.fpos.FpoRepository;
import com.kisannexus.orders.*;
import com.kisannexus.products.Product;
import com.kisannexus.products.ProductRepository;
import com.kisannexus.supply.SupplyListing;
import com.kisannexus.supply.SupplyRepository;
import com.kisannexus.supply.SupplyReservationService;
import com.kisannexus.authorization.RolePermissionRegistry;
import com.kisannexus.security.AuthenticatedPrincipal;
import com.kisannexus.security.JwtTokenType;
import com.kisannexus.users.RoleAccountRepository;
import com.kisannexus.users.UserRepository;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

import java.util.Set;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class SchemaWorkflowIntegrationTest {

    @Autowired private RegistrationService registrationService;
    @Autowired private AuthService authService;
    @Autowired private UserRepository userRepository;
    @Autowired private RoleAccountRepository roleAccountRepository;
    @Autowired private FarmerRepository farmerRepository;
    @Autowired private BuyerRepository buyerRepository;
    @Autowired private FpoRepository fpoRepository;
    @Autowired private FpoMemberRepository fpoMemberRepository;
    @Autowired private OtpRepository otpRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private RolePermissionRegistry rolePermissionRegistry;

    private void authenticateAs(Long userId, Long roleAccountId, UserRole role) {
        Set<String> authorities = rolePermissionRegistry.resolveAuthorities(role.name());
        AuthenticatedPrincipal principal = new AuthenticatedPrincipal(
                userId, roleAccountId, role.name(), JwtTokenType.ACCESS, authorities
        );
        var granted = authorities.stream().map(SimpleGrantedAuthority::new).toList();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, granted)
        );
    }
    @Autowired private ProductRepository productRepository;
    @Autowired private SupplyRepository supplyRepository;
    @Autowired private SupplyReservationService supplyReservationService;
    @Autowired private AggregationRepository aggregationRepository;
    @Autowired private AggregationService aggregationService;
    @Autowired private OrderService orderService;
    @Autowired private OrderStatusHistoryRepository orderStatusHistoryRepository;
    @Autowired private OrderItemRepository orderItemRepository;

    private void seedVerifiedEmailOtp(String email) {
        OtpVerification otp = new OtpVerification();
        otp.setDestination(email.trim().toLowerCase());
        otp.setPurpose(OtpPurpose.EMAIL_VERIFICATION);
        otp.setOtpHash(passwordEncoder.encode("123456"));
        otp.setExpiresAt(Instant.now().plus(5, ChronoUnit.MINUTES));
        otp.setAttempts(1);
        otp.setUsed(true);
        otp.setVerifiedAt(Instant.now());
        otpRepository.save(otp);
    }

    @Test
    void multiRoleIdentitySharesSingleUserAndEnforcesRolePickerAndEmailUniqueness() {
        String rawMobile = "9820011223";
        String e164 = "+919820011223";
        String sharedEmail = "kartik.multi@example.com";
        seedVerifiedEmailOtp(sharedEmail);

        // Register FARMER with mandatory identity email
        RegisterRequest farmerReq = new RegisterRequest();
        farmerReq.setFullName("Kartik Farmer");
        farmerReq.setMobileNumber(rawMobile);
        farmerReq.setEmail(sharedEmail);
        farmerReq.setPassword("SecurePass123");
        farmerReq.setLocation("Nashik");
        farmerReq.setRole(UserRole.FARMER);

        RegistrationResponse farmerRes = registrationService.register(farmerReq);
        assertEquals(e164, farmerRes.getMobileNumber());
        assertEquals(sharedEmail, farmerRes.getEmail());

        // Single active role login proceeds directly without role picker (even with mobileVerified = false)
        LoginRequest loginReq = new LoginRequest();
        loginReq.setIdentifier(rawMobile);
        loginReq.setPassword("SecurePass123");
        LoginResponse singleRoleLogin = authService.login(loginReq);
        assertFalse(singleRoleLogin.isRequiresRoleSelection());
        assertNotNull(singleRoleLogin.getAccessToken());
        assertEquals(UserRole.FARMER, singleRoleLogin.getSelectedRole().role());

        // Register BUYER on the same mobile identity using the SAME identity email
        seedVerifiedEmailOtp(sharedEmail);
        RegisterRequest buyerReq = new RegisterRequest();
        buyerReq.setFullName("Kartik Farmer");
        buyerReq.setMobileNumber(e164);
        buyerReq.setEmail(sharedEmail);
        buyerReq.setPassword("SecurePass123");
        buyerReq.setLocation("Pune");
        buyerReq.setRole(UserRole.BUYER);
        buyerReq.setBuyerType(BuyerType.WHOLESALE);

        RegistrationResponse buyerRes = registrationService.register(buyerReq);
        assertEquals(farmerRes.getId(), buyerRes.getId());
        assertNotEquals(farmerRes.getRoleAccountId(), buyerRes.getRoleAccountId());
        assertEquals(2, roleAccountRepository.findByUserId(farmerRes.getId()).size());
        assertTrue(buyerRepository.findByRoleAccountId(buyerRes.getRoleAccountId()).isPresent());

        // Duplicate same role under same identity must fail
        seedVerifiedEmailOtp(sharedEmail);
        assertThrows(IllegalArgumentException.class, () -> registrationService.register(farmerReq));

        // Multi-role login shows only FARMER and BUYER (never uncreated FPO)
        LoginResponse multiRoleLogin = authService.login(loginReq);
        assertTrue(multiRoleLogin.isRequiresRoleSelection());
        assertNull(multiRoleLogin.getAccessToken());
        assertNotNull(multiRoleLogin.getPreAuthToken());
        assertEquals(2, multiRoleLogin.getAvailableRoles().size());

        // Client cannot select an unowned FPO roleAccountId even with a valid PRE_AUTH principal
        AuthenticatedPrincipal preAuthPrincipal = new AuthenticatedPrincipal(
                farmerRes.getId(), null, null, JwtTokenType.PRE_AUTH, Set.of("PRE_AUTH"));
        SelectRoleRequest invalidSelect = new SelectRoleRequest();
        invalidSelect.setRoleAccountId(999999L);
        assertThrows(AccessDeniedException.class, () -> authService.selectRole(preAuthPrincipal, invalidSelect));

        // Another user with distinct email succeeds, while duplicate email across users is rejected
        seedVerifiedEmailOtp("priya.buyer@example.com");
        RegisterRequest otherUser = new RegisterRequest();
        otherUser.setFullName("Priya Buyer");
        otherUser.setMobileNumber("9820011224");
        otherUser.setEmail("priya.buyer@example.com");
        otherUser.setPassword("SecurePass123");
        otherUser.setLocation("Nagpur");
        otherUser.setRole(UserRole.BUYER);
        assertDoesNotThrow(() -> registrationService.register(otherUser));

        seedVerifiedEmailOtp("KARTIK.MULTI@example.com");
        RegisterRequest dupEmail = new RegisterRequest();
        dupEmail.setFullName("Duplicate Email");
        dupEmail.setMobileNumber("9820011225");
        dupEmail.setEmail("KARTIK.MULTI@example.com");
        dupEmail.setPassword("SecurePass123");
        dupEmail.setRole(UserRole.FARMER);
        assertThrows(IllegalArgumentException.class, () -> registrationService.register(dupEmail));
    }

    @Test
    void fpoRegistrationCreatesOrganizationAndAdminMembershipOrRollsBackAtomically() {
        String mobile = "+919820022334";
        String email = "fpo.admin@example.com";
        seedVerifiedEmailOtp(email);

        // Missing FPO name must roll back User, RoleAccount, and OTP consumption
        RegisterRequest badFpo = new RegisterRequest();
        badFpo.setFullName("FPO Admin");
        badFpo.setMobileNumber(mobile);
        badFpo.setEmail(email);
        badFpo.setPassword("SecurePass123");
        badFpo.setRole(UserRole.FPO);

        assertThrows(IllegalArgumentException.class, () -> registrationService.register(badFpo));
        assertFalse(userRepository.existsByMobileNumber(mobile));

        // Valid FPO registration creates User + RoleAccount + Fpo + FpoMember(ADMIN)
        badFpo.setFpoName("Sahyadri Producers FPO");
        badFpo.setFpoRegistrationNumber("FPO-REG-1001");
        badFpo.setOperatingArea("Nashik");

        RegistrationResponse res = registrationService.register(badFpo);
        assertTrue(fpoRepository.findById(res.getProfileId()).isPresent());
        var memberships = fpoMemberRepository.findByRoleAccountId(res.getRoleAccountId());
        assertEquals(1, memberships.size());
        assertEquals(FpoMembershipRole.ADMIN, memberships.get(0).getMembershipRole());
    }

    @Test
    void concurrentSupplyReservationsPreventOverAllocation() throws Exception {
        String farmerMobile = "+919820033445";
        String farmerEmail = "race.farmer@example.com";
        seedVerifiedEmailOtp(farmerEmail);
        RegisterRequest farmerReq = new RegisterRequest();
        farmerReq.setFullName("Race Farmer");
        farmerReq.setMobileNumber(farmerMobile);
        farmerReq.setEmail(farmerEmail);
        farmerReq.setPassword("SecurePass123");
        farmerReq.setRole(UserRole.FARMER);
        RegistrationResponse farmerRes = registrationService.register(farmerReq);
        Farmer farmer = farmerRepository.findById(farmerRes.getProfileId()).orElseThrow();

        Product product = new Product();
        product.setName("Test Tomato " + System.nanoTime());
        product.setCategory("Vegetables");
        product.setBaseUnit(QuantityUnit.KG);
        product = productRepository.save(product);

        SupplyListing listing = new SupplyListing();
        listing.setFarmer(farmer);
        listing.setProduct(product);
        listing.setQuantityAvailable(new BigDecimal("100.000"));
        listing.setQuantityReserved(BigDecimal.ZERO);
        listing.setUnit(QuantityUnit.KG);
        listing.setExpectedPricePerUnit(new BigDecimal("25.00"));
        listing.setQuality(QualityGrade.A);
        listing.setAvailableFrom(LocalDate.now());
        listing.setVerificationStatus(com.kisannexus.common.enums.SupplyEvidenceStatus.EVIDENCE_ACCEPTED);
        listing = supplyRepository.save(listing);

        Long listingId = listing.getId();
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        List<Future<Boolean>> futures = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            futures.add(pool.submit(() -> {
                ready.countDown();
                start.await(5, TimeUnit.SECONDS);
                authenticateAs(farmerRes.getId(), farmerRes.getRoleAccountId(), UserRole.BUYER);
                try {
                    supplyReservationService.reserveSupply(listingId, new BigDecimal("70.000"), QuantityUnit.KG);
                    return true;
                } catch (Exception ex) {
                    return false;
                } finally {
                    SecurityContextHolder.clearContext();
                }
            }));
        }
        ready.await(5, TimeUnit.SECONDS);
        start.countDown();

        int successes = 0;
        for (Future<Boolean> f : futures) {
            if (Boolean.TRUE.equals(f.get(10, TimeUnit.SECONDS))) {
                successes++;
            }
        }
        pool.shutdown();

        assertEquals(1, successes);
        SupplyListing reloaded = supplyRepository.findById(listingId).orElseThrow();
        assertEquals(0, reloaded.getQuantityReserved().compareTo(new BigDecimal("70.000")));
        assertEquals(SupplyStatus.PARTIALLY_ALLOCATED, reloaded.getStatus());
    }

    @Test
    void aggregationReconcilesContributionsAndOrderPreservesSnapshotsAndStatusHistory() {
        // Farmer + FPO + Buyer setup
        seedVerifiedEmailOtp("agg.farmer@example.com");
        RegisterRequest farmerReq = new RegisterRequest();
        farmerReq.setFullName("Agg Farmer");
        farmerReq.setMobileNumber("+919820044551");
        farmerReq.setEmail("agg.farmer@example.com");
        farmerReq.setPassword("SecurePass123");
        farmerReq.setRole(UserRole.FARMER);
        RegistrationResponse farmerAggRes = registrationService.register(farmerReq);
        Farmer farmer = farmerRepository.findById(farmerAggRes.getProfileId()).orElseThrow();

        seedVerifiedEmailOtp("agg.fpo@example.com");
        RegisterRequest fpoReq = new RegisterRequest();
        fpoReq.setFullName("Agg FPO");
        fpoReq.setMobileNumber("+919820044552");
        fpoReq.setEmail("agg.fpo@example.com");
        fpoReq.setPassword("SecurePass123");
        fpoReq.setRole(UserRole.FPO);
        fpoReq.setFpoName("Solapur FPO");
        RegistrationResponse fpoRegRes = registrationService.register(fpoReq);
        Fpo fpo = fpoRepository.findById(fpoRegRes.getProfileId()).orElseThrow();

        seedVerifiedEmailOtp("order.buyer@example.com");
        RegisterRequest buyerReq = new RegisterRequest();
        buyerReq.setFullName("Order Buyer");
        buyerReq.setMobileNumber("+919820044553");
        buyerReq.setEmail("order.buyer@example.com");
        buyerReq.setPassword("SecurePass123");
        buyerReq.setRole(UserRole.BUYER);
        RegistrationResponse buyerRes = registrationService.register(buyerReq);
        Buyer buyer = buyerRepository.findById(buyerRes.getProfileId()).orElseThrow();

        Product onion = new Product();
        onion.setName("Nashik Onion " + System.nanoTime());
        onion.setCategory("Vegetables");
        onion.setBaseUnit(QuantityUnit.KG);
        onion = productRepository.save(onion);

        SupplyListing lot1 = new SupplyListing();
        lot1.setFarmer(farmer);
        lot1.setProduct(onion);
        lot1.setQuantityAvailable(new BigDecimal("100.000"));
        lot1.setQuantityReserved(BigDecimal.ZERO);
        lot1.setUnit(QuantityUnit.KG);
        lot1.setExpectedPricePerUnit(new BigDecimal("30.00"));
        lot1.setQuality(QualityGrade.A);
        lot1.setAvailableFrom(LocalDate.now());
        lot1.setVerificationStatus(com.kisannexus.common.enums.SupplyEvidenceStatus.EVIDENCE_ACCEPTED);
        lot1 = supplyRepository.save(lot1);

        Aggregation agg = new Aggregation();
        agg.setFpo(fpo);
        agg.setProduct(onion);
        agg.setTargetQuantity(new BigDecimal("60.000"));
        agg.setUnit(QuantityUnit.KG);
        agg.setQualityGrade(QualityGrade.A);
        agg.setLocation("Solapur Hub");
        agg.setAggregationDate(LocalDate.now());
        agg = aggregationRepository.save(agg);

        try {
            authenticateAs(fpoRegRes.getId(), fpoRegRes.getRoleAccountId(), UserRole.FPO);
            aggregationService.addContribution(
                    agg.getId(),
                    lot1.getId(),
                    new BigDecimal("60.000"),
                    QuantityUnit.KG,
                    new BigDecimal("31.00")
            );

            Aggregation updatedAgg = aggregationRepository.findById(agg.getId()).orElseThrow();
            assertEquals(0, updatedAgg.getCommittedQuantity().compareTo(new BigDecimal("60.000")));
            assertEquals(AggregationStatus.READY, updatedAgg.getAggregationStatus());

            // Place direct order for remaining 40 KG as authenticated buyer
            authenticateAs(buyerRes.getId(), buyerRes.getRoleAccountId(), UserRole.BUYER);
            String originalProductName = onion.getName();
            Order order = orderService.placeDirectSupplyOrder(
                    buyer.getId(),
                    null,
                    "Pune Market Yard",
                    new BigDecimal("50.00"),
                    List.of(new OrderService.SupplyLineRequest(
                            lot1.getId(),
                            new BigDecimal("40.000"),
                            QuantityUnit.KG,
                            new BigDecimal("32.50")
                    )),
                    buyerRes.getId()
            );

            assertEquals(0, order.getSubtotal().compareTo(new BigDecimal("1300.00")));
            assertEquals(0, order.getTotalAmount().compareTo(new BigDecimal("1350.00")));

            // Editing product name must not overwrite historical order item snapshot
            onion.setName("Renamed Onion " + System.nanoTime());
            productRepository.save(onion);

            List<OrderItem> savedItems = orderItemRepository.findByOrderId(order.getId());
            assertEquals(1, savedItems.size());
            assertEquals(originalProductName, savedItems.get(0).getProductNameSnapshot());

            // Buyer cannot dispatch an order; fulfilling farmer performs lifecycle transitions
            assertThrows(AccessDeniedException.class, () ->
                    orderService.transitionStatus(order.getId(), OrderStatus.DISPATCHED, buyerRes.getId(), "Unauthorized"));

            authenticateAs(farmerAggRes.getId(), farmerAggRes.getRoleAccountId(), UserRole.FARMER);
            orderService.transitionStatus(order.getId(), OrderStatus.CONFIRMED, farmerAggRes.getId(), "Confirmed by farmer");
            orderService.transitionStatus(order.getId(), OrderStatus.DISPATCHED, farmerAggRes.getId(), "Dispatched");
            orderService.transitionStatus(order.getId(), OrderStatus.DELIVERED, farmerAggRes.getId(), "Delivered");

            List<OrderStatusHistory> history = orderStatusHistoryRepository.findByOrderIdOrderByChangedAtAsc(order.getId());
            assertEquals(4, history.size());
            assertNull(history.get(0).getPreviousStatus());
            assertEquals(OrderStatus.PENDING, history.get(0).getNewStatus());
            assertEquals(OrderStatus.DELIVERED, history.get(3).getNewStatus());

            authenticateAs(buyerRes.getId(), buyerRes.getRoleAccountId(), UserRole.BUYER);
            assertThrows(IllegalStateException.class, () ->
                    orderService.transitionStatus(order.getId(), OrderStatus.CANCELLED, buyerRes.getId(), "Too late"));
        } finally {
            SecurityContextHolder.clearContext();
        }
    }
}
