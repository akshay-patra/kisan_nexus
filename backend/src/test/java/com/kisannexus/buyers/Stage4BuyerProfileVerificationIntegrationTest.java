package com.kisannexus.buyers;

import com.kisannexus.common.enums.*;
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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.ObjectMapper;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class Stage4BuyerProfileVerificationIntegrationTest {

    @Autowired private WebApplicationContext context;
    @Autowired private UserRepository userRepository;
    @Autowired private RoleAccountRepository roleAccountRepository;
    @Autowired private BuyerRepository buyerRepository;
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
    void fullBuyerProfileVerificationDocumentsAddressesAndAclWorkflow() throws Exception {
        BuyerFixture buyerA = createBuyer("AgroFresh Wholesale Pvt Ltd", "+919870000101", "buyera.s4@example.com");
        BuyerFixture buyerB = createBuyer("Other Buyer B", "+919870000102", "buyerb.s4@example.com");
        String adminToken = createAdminToken();

        // 1. Update Business Info, Contact, and Location
        mockMvc.perform(put("/api/buyer/stage4/profile/business")
                        .header("Authorization", "Bearer " + buyerA.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "organizationName": "AgroFresh Wholesale Pvt Ltd",
                                  "tradeName": "AgroFresh",
                                  "buyerType": "WHOLESALE",
                                  "businessCategory": "Fresh Vegetables & Staples",
                                  "businessDescription": "Direct wholesale sourcing from FPOs across Maharashtra",
                                  "yearEstablished": 2019,
                                  "websiteUrl": "https://agrofresh.example.com",
                                  "registrationNumber": "CIN-U51200MH2019PTC123456",
                                  "taxId": "27AABCA1234F1Z5"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tradeName").value("AgroFresh"))
                .andExpect(jsonPath("$.verificationStatus").value("PENDING"))
                .andExpect(jsonPath("$.multiUserStaffSupported").value(false));

        mockMvc.perform(put("/api/buyer/stage4/profile/contact")
                        .header("Authorization", "Bearer " + buyerA.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "primaryContactName": "Vikram Kulkarni",
                                  "contactDesignation": "Procurement Head",
                                  "businessPhone": "+919870000199",
                                  "communicationPreference": "EMAIL"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.primaryContactName").value("Vikram Kulkarni"));

        mockMvc.perform(put("/api/buyer/stage4/profile/location")
                        .header("Authorization", "Bearer " + buyerA.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "registeredLocation": "APMC Market Yard, Pune, MH",
                                  "operationalLocation": "Pune & Nashik Belt",
                                  "deliveryLocation": "Gate 4, APMC Vashi, Navi Mumbai",
                                  "billingAddress": "Plot 18, APMC Market Yard, Pune 411037"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.profileCompletionPct").value(75));

        // 2. Upload compliance document -> buyer verification stays PENDING (never auto-verified)
        MockMultipartFile gstFile = new MockMultipartFile(
                "file", "gst-cert.pdf", "application/pdf", "%PDF-1.4\n%test-pdf-content".getBytes());

        MvcResult uploadRes = mockMvc.perform(multipart("/api/buyer/stage4/documents")
                        .file(gstFile)
                        .param("documentType", "GST_CERT")
                        .param("documentName", "Maharashtra GST Registration")
                        .header("Authorization", "Bearer " + buyerA.token()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.reviewStatus").value("PENDING"))
                .andReturn();

        Long docId = objectMapper.readTree(uploadRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(get("/api/buyer/stage4/verification")
                        .header("Authorization", "Bearer " + buyerA.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.overallVerificationStatus").value("PENDING"))
                .andExpect(jsonPath("$.overallUiStatus").value("SUBMITTED"))
                .andExpect(jsonPath("$.uploadedDocumentsCount").value(1));

        // 3. Cross-buyer ACL isolation: Buyer B cannot download Buyer A's document or verify via admin endpoint
        mockMvc.perform(get("/api/buyer/stage4/documents/" + docId + "/file")
                        .header("Authorization", "Bearer " + buyerB.token()))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/admin/buyers/" + buyerA.buyer().getId() + "/verify")
                        .header("Authorization", "Bearer " + buyerA.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"VERIFIED\"}"))
                .andExpect(status().isForbidden());

        // 4. Admin verifies Buyer A document and account
        mockMvc.perform(patch("/api/admin/buyers/documents/" + docId + "/review")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"VERIFIED\",\"reason\":\"GSTIN verified\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reviewStatus").value("VERIFIED"));

        mockMvc.perform(patch("/api/admin/buyers/" + buyerA.buyer().getId() + "/verify")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"VERIFIED\",\"reason\":\"All compliance docs verified\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verificationStatus").value("VERIFIED"));

        // 5. Delivery Address CRUD + isolation
        MvcResult addrRes = mockMvc.perform(post("/api/buyer/stage4/addresses")
                        .header("Authorization", "Bearer " + buyerA.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "label": "Pune Cold Storage",
                                  "contactPerson": "Vikram Kulkarni",
                                  "phoneNumber": "+919870000199",
                                  "buildingPremises": "Unit 7, Cold Chain Park",
                                  "streetLocality": "Market Yard Road",
                                  "cityTownVillage": "Pune",
                                  "district": "Pune",
                                  "state": "Maharashtra",
                                  "pinCode": "411037",
                                  "country": "India",
                                  "deliveryInstructions": "Call 30 mins before arrival",
                                  "isDefault": true
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.isDefault").value(true))
                .andReturn();

        Long addrId = objectMapper.readTree(addrRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(delete("/api/buyer/stage4/addresses/" + addrId)
                        .header("Authorization", "Bearer " + buyerB.token()))
                .andExpect(status().isForbidden());

        // 6. Buyer Stage 9 preferences & sessions parity
        mockMvc.perform(get("/api/buyer/stage9/preferences")
                        .header("Authorization", "Bearer " + buyerA.token()))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/buyer/stage9/security/sessions")
                        .header("Authorization", "Bearer " + buyerA.token()))
                .andExpect(status().isOk());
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
        b.setBuyerType(BuyerType.WHOLESALE);
        b.setVerificationStatus(VerificationStatus.PENDING);
        b.setProfilePublic(true);
        b = buyerRepository.save(b);

        String token = jwtService.generateAccessToken(
                u.getId(), ra.getId(), UserRole.BUYER.name(), u.getTokenVersion(),
                authorityResolver.resolveAuthorities(UserRole.BUYER.name()));
        return new BuyerFixture(b, token);
    }

    private String createAdminToken() {
        User u = new User();
        u.setFullName("Admin S4");
        u.setMobileNumber("+919870000999");
        u.setEmail("admin.s4@example.com");
        u.setEmailVerified(true);
        u.setPasswordHash("hashed");
        u.setMobileVerified(true);
        u.setIdentityStatus(IdentityStatus.ACTIVE);
        u = userRepository.save(u);

        RoleAccount ra = new RoleAccount();
        ra.setUser(u);
        ra.setRole(UserRole.ADMIN);
        ra.setRoleStatus(RoleStatus.ACTIVE);
        ra.setEmail(u.getEmail());
        ra.setEmailVerified(true);
        ra = roleAccountRepository.save(ra);

        return jwtService.generateAccessToken(
                u.getId(), ra.getId(), UserRole.ADMIN.name(), u.getTokenVersion(),
                authorityResolver.resolveAuthorities(UserRole.ADMIN.name()));
    }

    private record BuyerFixture(Buyer buyer, String token) {
    }
}
