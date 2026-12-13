package com.kisannexus.communication;

import com.kisannexus.authentication.RefreshToken;
import com.kisannexus.authentication.RefreshTokenRepository;
import com.kisannexus.buyers.Buyer;
import com.kisannexus.buyers.BuyerRepository;
import com.kisannexus.common.enums.*;
import com.kisannexus.farmers.Farmer;
import com.kisannexus.farmers.FarmerRepository;
import com.kisannexus.security.AuthorityResolver;
import com.kisannexus.security.JwtService;
import com.kisannexus.users.RoleAccount;
import com.kisannexus.users.RoleAccountRepository;
import com.kisannexus.users.User;
import com.kisannexus.users.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class FarmerStage9IntegrationTest {

    @Autowired private WebApplicationContext context;
    @Autowired private UserRepository userRepository;
    @Autowired private RoleAccountRepository roleAccountRepository;
    @Autowired private FarmerRepository farmerRepository;
    @Autowired private BuyerRepository buyerRepository;
    @Autowired private RefreshTokenRepository refreshTokenRepository;
    @Autowired private UserPreferenceRepository userPreferenceRepository;
    @Autowired private JwtService jwtService;
    @Autowired private AuthorityResolver authorityResolver;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private ObjectMapper objectMapper;

    private MockMvc mockMvc;

    @BeforeEach
    void setup() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Test
    void fullNotificationMessagingSupportFaqSettingsAndSecurityWorkflow() throws Exception {
        User farmerUser = createUser("Stage9 Farmer", "+919700001111", "s9farmer@example.com");
        RoleAccount farmerRa = createRoleAccount(farmerUser, UserRole.FARMER);
        Farmer farmer = new Farmer();
        farmer.setRoleAccount(farmerRa);
        farmer.setFarmLocation("Jalna, MH");
        farmer.setVerificationStatus(VerificationStatus.VERIFIED);
        farmer = farmerRepository.save(farmer);

        User otherFarmerUser = createUser("Other S9 Farmer", "+919700001122", "s9other@example.com");
        RoleAccount otherRa = createRoleAccount(otherFarmerUser, UserRole.FARMER);
        Farmer otherFarmer = new Farmer();
        otherFarmer.setRoleAccount(otherRa);
        otherFarmer.setFarmLocation("Pune, MH");
        otherFarmer.setVerificationStatus(VerificationStatus.VERIFIED);
        farmerRepository.save(otherFarmer);

        User buyerUser = createUser("Stage9 Buyer", "+919700002222", "s9buyer@example.com");
        RoleAccount buyerRa = createRoleAccount(buyerUser, UserRole.BUYER);
        Buyer buyer = new Buyer();
        buyer.setRoleAccount(buyerRa);
        buyer.setName("S9 Buyer");
        buyer.setOrganizationName("S9 Fresh Foods");
        buyer.setBuyerType(BuyerType.WHOLESALE);
        buyer.setRegisteredLocation("Pune");
        buyer.setDeliveryLocation("Pune");
        buyer.setVerificationStatus(VerificationStatus.VERIFIED);
        buyer = buyerRepository.save(buyer);

        User adminUser = createUser("Stage9 Admin", "+919700003333", "s9admin@example.com");
        RoleAccount adminRa = createRoleAccount(adminUser, UserRole.ADMIN);

        String farmerToken = tokenFor(farmerUser, farmerRa);
        String otherFarmerToken = tokenFor(otherFarmerUser, otherRa);
        String buyerToken = tokenFor(buyerUser, buyerRa);
        String adminToken = tokenFor(adminUser, adminRa);

        // 1. Shared Farmer <-> Buyer Messaging
        MvcResult convRes = mockMvc.perform(post("/api/buyer/stage9/conversations")
                        .header("Authorization", "Bearer " + buyerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"counterpartyId":%d,"subject":"Onion Harvest Inquiry"}
                                """.formatted(farmer.getId())))
                .andExpect(status().isCreated())
                .andReturn();
        long convId = objectMapper.readTree(convRes.getResponse().getContentAsString()).get("id").asLong();

        MvcResult msgRes = mockMvc.perform(post("/api/buyer/stage9/conversations/" + convId + "/messages")
                        .header("Authorization", "Bearer " + buyerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"body":"Can you supply 15 quintals tomorrow?","idempotencyKey":"idem-s9-msg-1"}
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        long msgId = objectMapper.readTree(msgRes.getResponse().getContentAsString()).get("id").asLong();

        // Farmer receives notification & reads conversation
        mockMvc.perform(get("/api/farmer/stage9/notifications")
                        .header("Authorization", "Bearer " + farmerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unreadCount").value(1));

        mockMvc.perform(get("/api/farmer/stage9/conversations/" + convId)
                        .header("Authorization", "Bearer " + farmerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.messages[0].body").value("Can you supply 15 quintals tomorrow?"));

        // Other farmer cannot access private conversation (403)
        mockMvc.perform(get("/api/farmer/stage9/conversations/" + convId)
                        .header("Authorization", "Bearer " + otherFarmerToken))
                .andExpect(status().isForbidden());

        // Report message works
        mockMvc.perform(post("/api/farmer/stage9/messages/" + msgId + "/report")
                        .header("Authorization", "Bearer " + farmerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"reason":"Spam test"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reported").value(true));

        mockMvc.perform(post("/api/buyer/stage9/conversations/" + convId + "/archive")
                        .header("Authorization", "Bearer " + buyerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ARCHIVED"));

        // 2. Admin creates FAQ (Farmer denied 403)
        mockMvc.perform(post("/api/admin/stage9/faqs")
                        .header("Authorization", "Bearer " + farmerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"category":"Orders & Delivery","question":"Test FAQ?","answer":"Test Answer.","published":true}
                                """))
                .andExpect(status().isForbidden());

        MvcResult faqRes = mockMvc.perform(post("/api/admin/stage9/faqs")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"category":"Orders & Delivery","question":"How to track delivery?","answer":"Open Logistics > Delivery Tracking.","published":true}
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        long faqId = objectMapper.readTree(faqRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/farmer/stage9/faqs/" + faqId + "/feedback?helpful=true")
                        .header("Authorization", "Bearer " + farmerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.helpfulCount").value(1));

        // 3. Support Tickets: Farmer creates -> Admin responds
        MvcResult tktRes = mockMvc.perform(post("/api/farmer/stage9/tickets")
                        .header("Authorization", "Bearer " + farmerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"category":"PAYMENT","relatedModule":"Settlements","subject":"Settlement query","description":"Need clarification on payout timeline."}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andReturn();
        long ticketId = objectMapper.readTree(tktRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(patch("/api/admin/stage9/tickets/" + ticketId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"IN_PROGRESS","replyMessage":"Checking payout status with finance team."}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.messages[0].senderRole").value("ADMIN"));

        // 4. Notification Preferences & Account Preferences (mr language)
        mockMvc.perform(put("/api/farmer/stage9/notification-preferences")
                        .header("Authorization", "Bearer " + farmerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"inAppEnabled":true,"emailEnabled":false,"smsEnabled":false,"pushEnabled":false,"buyerInquiriesEnabled":true,"negotiationsEnabled":true,"ordersEnabled":true,"deliveryUpdatesEnabled":true,"paymentUpdatesEnabled":true,"settlementUpdatesEnabled":true,"supplyVerificationEnabled":true,"supportTicketsEnabled":true,"announcementsEnabled":true}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.emailEnabled").value(false));

        mockMvc.perform(put("/api/farmer/stage9/preferences")
                        .header("Authorization", "Bearer " + farmerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"preferredLanguage":"mr","dateFormat":"DD/MM/YYYY","numberFormat":"en-IN","currencyDisplay":"INR","timezone":"Asia/Kolkata","profilePublic":true,"allowBuyerMessages":true,"highContrast":false}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.preferredLanguage").value("mr"));

        // 5. Active Sessions & Revocation + Change Password
        RefreshToken rt = new RefreshToken();
        rt.setUser(farmerUser);
        rt.setRoleAccount(farmerRa);
        rt.setTokenFamilyId(UUID.randomUUID());
        rt.setTokenHash("hash-" + UUID.randomUUID());
        rt.setExpiresAt(Instant.now().plusSeconds(3600));
        rt.setAbsoluteExpiresAt(Instant.now().plusSeconds(86400));
        rt.setUserAgent("Mozilla/5.0 Test");
        rt.setIpAddress("127.0.0.1");
        rt = refreshTokenRepository.save(rt);

        mockMvc.perform(get("/api/farmer/stage9/security/sessions")
                        .header("Authorization", "Bearer " + farmerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].ipAddress").value("127.0.0.1"));

        mockMvc.perform(delete("/api/farmer/stage9/security/sessions/" + rt.getId())
                        .header("Authorization", "Bearer " + farmerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.revoked").value(true));

        // Wrong current password rejected (403)
        mockMvc.perform(post("/api/farmer/stage9/security/change-password")
                        .header("Authorization", "Bearer " + farmerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"currentPassword":"WrongPassword@1","newPassword":"NewStrongPass#2026"}
                                """))
                .andExpect(status().isForbidden());

        // Correct current password succeeds
        mockMvc.perform(post("/api/farmer/stage9/security/change-password")
                        .header("Authorization", "Bearer " + farmerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"currentPassword":"InitialPass#2026","newPassword":"NewStrongPass#2026"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.changed").value(true));
    }

    @Test
    void preferredSuppliersAreBuyerScopedAndSupplierMessageOptOutBlocksNewConversations() throws Exception {
        User farmerUser = createUser("Preferred S9 Farmer", "+919700004111", "s9preferred@example.com");
        RoleAccount farmerRa = createRoleAccount(farmerUser, UserRole.FARMER);
        Farmer farmer = new Farmer();
        farmer.setRoleAccount(farmerRa);
        farmer.setFarmLocation("Jalna, MH");
        farmer.setVerificationStatus(VerificationStatus.VERIFIED);
        farmer = farmerRepository.save(farmer);

        UserPreference preference = new UserPreference();
        preference.setUser(farmerUser);
        preference.setAllowBuyerMessages(false);
        userPreferenceRepository.save(preference);

        User buyerUser = createUser("Preferred S9 Buyer", "+919700004222", "s9preferredbuyer@example.com");
        RoleAccount buyerRa = createRoleAccount(buyerUser, UserRole.BUYER);
        Buyer buyer = new Buyer();
        buyer.setRoleAccount(buyerRa);
        buyer.setName("Preferred S9 Buyer");
        buyer.setBuyerType(BuyerType.WHOLESALE);
        buyer.setVerificationStatus(VerificationStatus.VERIFIED);
        buyerRepository.save(buyer);

        User otherBuyerUser = createUser("Other Preferred S9 Buyer", "+919700004333", "s9otherbuyer@example.com");
        RoleAccount otherBuyerRa = createRoleAccount(otherBuyerUser, UserRole.BUYER);
        Buyer otherBuyer = new Buyer();
        otherBuyer.setRoleAccount(otherBuyerRa);
        otherBuyer.setName("Other Preferred S9 Buyer");
        otherBuyer.setBuyerType(BuyerType.WHOLESALE);
        otherBuyer.setVerificationStatus(VerificationStatus.VERIFIED);
        buyerRepository.save(otherBuyer);

        String buyerToken = tokenFor(buyerUser, buyerRa);
        String otherBuyerToken = tokenFor(otherBuyerUser, otherBuyerRa);

        mockMvc.perform(post("/api/buyer/stage9/suppliers/preferred/" + farmer.getId())
                        .header("Authorization", "Bearer " + buyerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.supplierId").value(farmer.getId()));

        mockMvc.perform(get("/api/buyer/stage9/suppliers/preferred")
                        .header("Authorization", "Bearer " + buyerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));

        mockMvc.perform(get("/api/buyer/stage9/suppliers/preferred")
                        .header("Authorization", "Bearer " + otherBuyerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        mockMvc.perform(post("/api/buyer/stage9/conversations")
                        .header("Authorization", "Bearer " + buyerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"counterpartyId":%d,"subject":"New inquiry"}
                                """.formatted(farmer.getId())))
                .andExpect(status().isForbidden());
    }

    private User createUser(String name, String mobile, String email) {
        User u = new User();
        u.setFullName(name);
        u.setMobileNumber(mobile);
        u.setEmail(email);
        u.setEmailVerified(true);
        u.setMobileVerified(true);
        u.setPasswordHash(passwordEncoder.encode("InitialPass#2026"));
        u.setIdentityStatus(IdentityStatus.ACTIVE);
        return userRepository.save(u);
    }

    private RoleAccount createRoleAccount(User u, UserRole role) {
        RoleAccount ra = new RoleAccount();
        ra.setUser(u);
        ra.setRole(role);
        ra.setRoleStatus(RoleStatus.ACTIVE);
        ra.setEmail(u.getEmail());
        ra.setEmailVerified(true);
        ra.setProfileCompleted(true);
        return roleAccountRepository.save(ra);
    }

    private String tokenFor(User u, RoleAccount ra) {
        return jwtService.generateAccessToken(
                u.getId(), ra.getId(), ra.getRole().name(), u.getTokenVersion(),
                authorityResolver.resolveAuthorities(ra.getRole().name()));
    }
}
