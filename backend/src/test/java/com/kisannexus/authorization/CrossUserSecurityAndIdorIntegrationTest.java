package com.kisannexus.authorization;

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
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class CrossUserSecurityAndIdorIntegrationTest {

    private static final AtomicLong SEQ = new AtomicLong(9400000000L);

    @Autowired private WebApplicationContext context;
    @Autowired private UserRepository userRepository;
    @Autowired private RoleAccountRepository roleAccountRepository;
    @Autowired private FarmerRepository farmerRepository;
    @Autowired private BuyerRepository buyerRepository;
    @Autowired private FpoRepository fpoRepository;
    @Autowired private FpoMemberRepository fpoMemberRepository;
    @Autowired private ProductRepository productRepository;
    @Autowired private SupplyRepository supplyRepository;
    @Autowired private RolePermissionRegistry permissionRegistry;
    @Autowired private JwtService jwtService;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private ObjectMapper objectMapper;

    private MockMvc mockMvc;
    private Product product;

    @BeforeEach
    void setup() {
        this.mockMvc = MockMvcBuilders.webAppContextSetup(this.context)
                .apply(springSecurity())
                .build();

        product = new Product();
        product.setName("IDOR Onion " + System.nanoTime());
        product.setCategory("Vegetables");
        product.setBaseUnit(QuantityUnit.KG);
        product = productRepository.saveAndFlush(product);
    }

    @Test
    void profileEndpointsPreventCrossUserMutationAndEnforceInputValidation() throws Exception {
        User uA = createUser("Profile Farmer A");
        RoleAccount raFA = createRole(uA, UserRole.FARMER);
        Farmer fA = createFarmer(raFA, "Solapur");
        String tokFA = token(uA, raFA);

        User uB = createUser("Profile Farmer B");
        RoleAccount raFB = createRole(uB, UserRole.FARMER);
        Farmer fB = createFarmer(raFB, "Sangli");
        String tokFB = token(uB, raFB);

        // Farmer B updating profile only touches Farmer B, never Farmer A
        mockMvc.perform(put("/api/farmer/profile")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokFB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"farmLocation\":\"Kolhapur\",\"farmSize\":12.50}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.farmerId").value(fB.getId()))
                .andExpect(jsonPath("$.farmLocation").value("Kolhapur"));

        Farmer reloadedA = farmerRepository.findById(fA.getId()).orElseThrow();
        assertEquals("Solapur", reloadedA.getFarmLocation());

        // Negative farmSize rejected with 400
        mockMvc.perform(put("/api/farmer/profile")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokFA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"farmSize\":-5.0}"))
                .andExpect(status().isBadRequest());

        // Cross-role access blocked with 403
        mockMvc.perform(get("/api/buyer/profile")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokFA))
                .andExpect(status().isForbidden());
    }

    @Test
    void buyerCannotCancelAnotherBuyersOrderAndFpoCannotHijackForeignAggregation() throws Exception {
        User uFA = createUser("Supply Farmer");
        RoleAccount raFA = createRole(uFA, UserRole.FARMER);
        Farmer fA = createFarmer(raFA, "Pune");
        String tokFA = token(uFA, raFA);

        SupplyListing listing = new SupplyListing();
        listing.setFarmer(fA);
        listing.setProduct(product);
        listing.setQuantityAvailable(new BigDecimal("100.000"));
        listing.setQuantityReserved(BigDecimal.ZERO);
        listing.setUnit(QuantityUnit.KG);
        listing.setExpectedPricePerUnit(new BigDecimal("25.00"));
        listing.setQuality(QualityGrade.A);
        listing.setAvailableFrom(LocalDate.now());
        listing.setVerificationStatus(com.kisannexus.common.enums.SupplyEvidenceStatus.EVIDENCE_ACCEPTED);
        listing = supplyRepository.saveAndFlush(listing);

        User uBA = createUser("Order Owner Buyer A");
        RoleAccount raBA = createRole(uBA, UserRole.BUYER);
        createBuyer(raBA, "AlphaCo");
        String tokBA = token(uBA, raBA);

        User uBB = createUser("Attacker Buyer B");
        RoleAccount raBB = createRole(uBB, UserRole.BUYER);
        createBuyer(raBB, "BetaCo");
        String tokBB = token(uBB, raBB);

        MvcResult orderRes = mockMvc.perform(post("/api/orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokBA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "deliveryAddressSnapshot": "Owner Warehouse",
                                    "lines": [{"supplyListingId": %d, "quantity": 10, "unit": "KG"}]
                                }
                                """.formatted(listing.getId())))
                .andExpect(status().isCreated())
                .andReturn();
        Long orderId = objectMapper.readTree(orderRes.getResponse().getContentAsString()).get("id").asLong();

        // Buyer B cannot cancel Buyer A's order -> 403
        mockMvc.perform(patch("/api/orders/" + orderId + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokBB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nextStatus\":\"CANCELLED\",\"note\":\"IDOR cancel\"}"))
                .andExpect(status().isForbidden());

        // Buyer A can cancel Buyer A's own order -> 200
        mockMvc.perform(patch("/api/orders/" + orderId + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokBA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nextStatus\":\"CANCELLED\",\"note\":\"Changed mind\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        // Outsider FPO cannot contribute to or read another FPO's aggregation
        User uFpoA = createUser("FPO Owner");
        RoleAccount raFpoA = createRole(uFpoA, UserRole.FPO);
        Fpo fpoA = createFpo(raFpoA, "Owner FPO");
        String tokFpoA = token(uFpoA, raFpoA);

        User uFpoB = createUser("FPO Intruder");
        RoleAccount raFpoB = createRole(uFpoB, UserRole.FPO);
        createFpo(raFpoB, "Intruder FPO");
        String tokFpoB = token(uFpoB, raFpoB);

        MvcResult aggRes = mockMvc.perform(post("/api/fpo/" + fpoA.getId() + "/aggregations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokFpoA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"productId": %d, "targetQuantity": 100, "unit": "KG", "location": "Hub A", "aggregationDate": "%s"}
                                """.formatted(product.getId(), LocalDate.now().plusDays(3))))
                .andExpect(status().isCreated())
                .andReturn();
        Long aggId = objectMapper.readTree(aggRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/fpo/aggregations/" + aggId + "/contributions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokFpoB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"supplyListingId": %d, "quantity": 5, "unit": "KG"}
                                """.formatted(listing.getId())))
                .andExpect(status().isForbidden());

        // Unrelated Farmer A (not FPO role) cannot use /api/fpo/** -> 403
        mockMvc.perform(post("/api/fpo/aggregations/" + aggId + "/contributions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokFA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"supplyListingId": %d, "quantity": 5, "unit": "KG"}
                                """.formatted(listing.getId())))
                .andExpect(status().isForbidden());
    }

    @Test
    void blocksPrivilegeEscalationOnAdminAndRoleEndpointsAndHandlesSqlInjectionPayloadsSafely() throws Exception {
        User uA = createUser("Escalation User A");
        RoleAccount raA = createRole(uA, UserRole.FARMER);
        String tokA = token(uA, raA);

        User uB = createUser("Target User B");
        RoleAccount raB = createRole(uB, UserRole.BUYER);

        // Non-admin cannot attach roles to any user -> 403
        mockMvc.perform(post("/api/auth/users/" + uA.getId() + "/roles")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"ADMIN\"}"))
                .andExpect(status().isForbidden());

        // Verified ADMIN can attach FARMER/BUYER/FPO role, never ADMIN
        User adminUser = createUser("Verified Admin");
        RoleAccount adminRole = createRole(adminUser, UserRole.ADMIN);
        String adminTok = token(adminUser, adminRole);

        mockMvc.perform(post("/api/auth/users/" + uA.getId() + "/roles")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminTok)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"ADMIN\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/auth/users/" + uA.getId() + "/roles")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminTok)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"BUYER\",\"organizationName\":\"Admin Attached Buyer\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("BUYER"));

        // User A using PRE_AUTH cannot select User B's roleAccountId -> 403
        String preAuthA = jwtService.generatePreAuthToken(uA.getId());
        mockMvc.perform(post("/api/auth/role/select")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + preAuthA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roleAccountId\":" + raB.getId() + "}"))
                .andExpect(status().isForbidden());

        // SQL injection attempts never cause 500 or bypass auth
        long userCountBefore = userRepository.count();
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"' OR '1'='1\",\"password\":\"' OR '1'='1\"}"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/auth/forgot-password")
                        .header("X-Forwarded-For", "198.51.100.240")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"victim@example.com' OR 1=1--\"}"))
                .andExpect(status().isBadRequest());

        assertEquals(userCountBefore, userRepository.count());
    }

    private User createUser(String name) {
        long n = SEQ.incrementAndGet();
        User u = new User();
        u.setFullName(name);
        u.setMobileNumber("+91" + n);
        u.setEmail("sec." + n + "@example.com");
        u.setEmailVerified(true);
        u.setMobileVerified(false);
        u.setPasswordHash(passwordEncoder.encode("StrongPass1234"));
        u.setIdentityStatus(IdentityStatus.ACTIVE);
        return userRepository.saveAndFlush(u);
    }

    private RoleAccount createRole(User u, UserRole role) {
        RoleAccount ra = new RoleAccount();
        ra.setUser(u);
        ra.setRole(role);
        ra.setRoleStatus(RoleStatus.ACTIVE);
        ra.setEmailVerified(true);
        return roleAccountRepository.saveAndFlush(ra);
    }

    private Farmer createFarmer(RoleAccount ra, String location) {
        Farmer f = new Farmer();
        f.setRoleAccount(ra);
        f.setFarmLocation(location);
        return farmerRepository.saveAndFlush(f);
    }

    private Buyer createBuyer(RoleAccount ra, String name) {
        Buyer b = new Buyer();
        b.setRoleAccount(ra);
        b.setName(name);
        b.setBuyerType(BuyerType.WHOLESALE);
        b.setDeliveryLocation("Market " + name);
        return buyerRepository.saveAndFlush(b);
    }

    private Fpo createFpo(RoleAccount ra, String name) {
        Fpo fpo = new Fpo();
        fpo.setFpoName(name);
        fpo.setLocation("Pune");
        fpo = fpoRepository.saveAndFlush(fpo);

        FpoMember m = new FpoMember();
        m.setFpo(fpo);
        m.setRoleAccount(ra);
        m.setMembershipRole(FpoMembershipRole.ADMIN);
        m.setMembershipStatus(MembershipStatus.ACTIVE);
        fpoMemberRepository.saveAndFlush(m);
        return fpo;
    }

    private String token(User u, RoleAccount ra) {
        return jwtService.generateAccessToken(
                u.getId(),
                ra.getId(),
                ra.getRole().name(),
                u.getTokenVersion(),
                permissionRegistry.resolveAuthorities(ra.getRole().name())
        );
    }
}
