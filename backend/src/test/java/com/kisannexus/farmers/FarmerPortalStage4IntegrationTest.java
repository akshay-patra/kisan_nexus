package com.kisannexus.farmers;

import com.kisannexus.common.enums.*;
import com.kisannexus.products.Product;
import com.kisannexus.products.ProductRepository;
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
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import static org.hamcrest.Matchers.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class FarmerPortalStage4IntegrationTest {

    @Autowired private WebApplicationContext context;
    @Autowired private UserRepository userRepository;
    @Autowired private RoleAccountRepository roleAccountRepository;
    @Autowired private FarmerRepository farmerRepository;
    @Autowired private ProductRepository productRepository;
    @Autowired private JwtService jwtService;
    @Autowired private AuthorityResolver authorityResolver;
    @Autowired private ObjectMapper objectMapper;

    private MockMvc mockMvc;

    @BeforeEach
    void setupMockMvc() {
        this.mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @Test
    void farmerProfileUpdatePhotoAndCompletionWorkSafely() throws Exception {
        FarmerFixture farmerA = createFarmer("Ramesh Patil", "+919800000101", "ramesh.s4@example.com");
        createFarmer("Suresh Jadhav", "+919800000102", "suresh.s4@example.com");

        // Update personal & contact fields
        mockMvc.perform(put("/api/farmer/profile")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerA.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "Ramesh B. Patil",
                                  "email": "ramesh.s4@example.com",
                                  "preferredLanguage": "mr",
                                  "gender": "MALE",
                                  "village": "Barshi",
                                  "taluka": "Barshi",
                                  "district": "Solapur",
                                  "state": "Maharashtra",
                                  "pinCode": "413401",
                                  "residentialAddress": "Plot 12, Barshi",
                                  "communicationAddress": "Plot 12, Barshi",
                                  "contactPreference": "WHATSAPP",
                                  "farmingType": "ORGANIC",
                                  "farmSize": 4.5,
                                  "farmSizeUnit": "ACRE"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Ramesh B. Patil"))
                .andExpect(jsonPath("$.district").value("Solapur"))
                .andExpect(jsonPath("$.pinCode").value("413401"))
                .andExpect(jsonPath("$.preferredLanguage").value("mr"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.completionBreakdown", hasSize(5)));

        // Duplicate email belonging to Farmer B must be rejected
        mockMvc.perform(put("/api/farmer/profile")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerA.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"suresh.s4@example.com\"}"))
                .andExpect(status().isBadRequest());

        // Invalid PIN code rejected
        mockMvc.perform(put("/api/farmer/profile")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerA.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pinCode\":\"0123\"}"))
                .andExpect(status().isBadRequest());

        // Profile photo upload & retrieval
        byte[] pngHeader = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00, 0x01};
        MockMultipartFile photo = new MockMultipartFile("file", "avatar.png", "image/png", pngHeader);
        mockMvc.perform(multipart("/api/farmer/profile/photo")
                        .file(photo)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerA.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hasProfilePhoto").value(true));

        mockMvc.perform(get("/api/farmer/profile/photo")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerA.token()))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_PNG));

        mockMvc.perform(delete("/api/farmer/profile/photo")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerA.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hasProfilePhoto").value(false));
    }

    @Test
    void farmsCropsDocumentsSupportFullLifecycleAndStrictOwnershipIsolation() throws Exception {
        FarmerFixture farmerA = createFarmer("Kisan One", "+919800000201", "kisan1.s4@example.com");
        FarmerFixture farmerB = createFarmer("Kisan Two", "+919800000202", "kisan2.s4@example.com");
        String buyerToken = createBuyerToken("Buyer User", "+919800000203");

        Product tomato = new Product();
        tomato.setName("Stage4Tomato-" + System.nanoTime());
        tomato.setCategory("Vegetables");
        tomato.setBaseUnit(QuantityUnit.KG);
        tomato.setActive(true);
        tomato = productRepository.save(tomato);

        // 1. Farm validation & creation
        mockMvc.perform(post("/api/farmer/farms")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerA.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "farmName": "Invalid Area Farm",
                                  "totalArea": 2.0,
                                  "cultivatedArea": 5.0,
                                  "ownershipType": "OWNED"
                                }
                                """))
                .andExpect(status().isBadRequest());

        MvcResult farmRes = mockMvc.perform(post("/api/farmer/farms")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerA.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "farmName": "Green Valley Plot",
                                  "village": "Paithan",
                                  "district": "Chhatrapati Sambhajinagar",
                                  "state": "Maharashtra",
                                  "pinCode": "431107",
                                  "totalArea": 5.00,
                                  "cultivatedArea": 3.50,
                                  "availableArea": 1.50,
                                  "areaUnit": "ACRE",
                                  "ownershipType": "LEASED",
                                  "surveyNumber": "Gat-104",
                                  "leaseDetails": "3-year crop share agreement",
                                  "irrigationAvailable": true,
                                  "waterSource": "BOREWELL",
                                  "irrigationType": "DRIP",
                                  "protectedCultivation": false
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.farmName").value("Green Valley Plot"))
                .andExpect(jsonPath("$.ownershipType").value("LEASED"))
                .andReturn();
        long farmId = objectMapper.readTree(farmRes.getResponse().getContentAsString()).get("id").asLong();

        // Update farm coordinates
        mockMvc.perform(put("/api/farmer/farms/" + farmId + "/location")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerA.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "village": "Paithan",
                                  "latitude": 19.4774,
                                  "longitude": 75.3852,
                                  "locationAccuracyMeters": 12
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.latitude").value(19.4774));

        // Farmer B cannot mutate Farmer A's farm
        mockMvc.perform(put("/api/farmer/farms/" + farmId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerB.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "farmName": "Hijacked Farm",
                                  "totalArea": 1.0,
                                  "ownershipType": "OWNED"
                                }
                                """))
                .andExpect(status().isForbidden());

        // Buyer cannot access farmer farms
        mockMvc.perform(get("/api/farmer/farms")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + buyerToken))
                .andExpect(status().isForbidden());

        // 2. Crop validation (invalid dates rejected) & creation
        mockMvc.perform(post("/api/farmer/crops")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerA.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "farmId": %d,
                                  "cropName": "%s",
                                  "season": "KHARIF",
                                  "sowingDate": "2026-07-15",
                                  "expectedHarvestDate": "2026-06-01"
                                }
                                """.formatted(farmId, tomato.getName())))
                .andExpect(status().isBadRequest());

        MvcResult cropRes = mockMvc.perform(post("/api/farmer/crops")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerA.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "farmId": %d,
                                  "productId": %d,
                                  "cropName": "%s",
                                  "cropVariety": "Arka Rakshak",
                                  "plotReference": "Block A",
                                  "season": "KHARIF",
                                  "cultivatedArea": 2.0,
                                  "areaUnit": "ACRE",
                                  "sowingDate": "2026-06-15",
                                  "expectedHarvestDate": "2026-09-20",
                                  "growthStage": "VEGETATIVE",
                                  "cropStatus": "ACTIVE",
                                  "irrigationMethod": "DRIP"
                                }
                                """.formatted(farmId, tomato.getId(), tomato.getName())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.cropVariety").value("Arka Rakshak"))
                .andExpect(jsonPath("$.cropStatus").value("ACTIVE"))
                .andReturn();
        long cropId = objectMapper.readTree(cropRes.getResponse().getContentAsString()).get("id").asLong();

        // Add cultivation activity & update harvest
        mockMvc.perform(post("/api/farmer/crops/" + cropId + "/activities")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerA.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "activityDate": "2026-07-05",
                                  "activityType": "FERTILIZATION",
                                  "growthStage": "FLOWERING",
                                  "description": "Applied organic vermicompost basal dose"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.growthStage").value("FLOWERING"));

        // Farmer B cannot log activity or delete Farmer A's crop
        mockMvc.perform(delete("/api/farmer/crops/" + cropId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerB.token()))
                .andExpect(status().isForbidden());

        // 3. Document upload, reject fake extension/content, replace, authorized download
        MockMultipartFile invalidFile = new MockMultipartFile(
                "file", "script.exe", "application/octet-stream", "MZ_NOT_PDF".getBytes());
        mockMvc.perform(multipart("/api/farmer/documents")
                        .file(invalidFile)
                        .param("documentType", "LAND_RECORD")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerA.token()))
                .andExpect(status().isBadRequest());

        byte[] pdfBytes = "%PDF-1.4\n1 0 obj\n<<>>\nendobj\n".getBytes();
        MockMultipartFile validPdf = new MockMultipartFile(
                "file", "7-12-extract.pdf", "application/pdf", pdfBytes);
        MvcResult docRes = mockMvc.perform(multipart("/api/farmer/documents")
                        .file(validPdf)
                        .param("documentType", "LAND_RECORD")
                        .param("documentCategory", "LAND")
                        .param("documentName", "7/12 Land Extract")
                        .param("farmId", String.valueOf(farmId))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerA.token()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.reviewStatus").value("PENDING"))
                .andExpect(jsonPath("$.effectiveStatus").value("PENDING"))
                .andReturn();
        JsonNode docNode = objectMapper.readTree(docRes.getResponse().getContentAsString());
        long docId = docNode.get("id").asLong();

        // Owner downloads file cleanly
        mockMvc.perform(get("/api/farmer/documents/" + docId + "/file")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerA.token()))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF));

        // Farmer B cannot download Farmer A's document
        mockMvc.perform(get("/api/farmer/documents/" + docId + "/file")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerB.token()))
                .andExpect(status().isForbidden());

        // Replace document stays PENDING
        MockMultipartFile replacementPdf = new MockMultipartFile(
                "file", "7-12-updated.pdf", "application/pdf", pdfBytes);
        mockMvc.perform(multipart("/api/farmer/documents/" + docId + "/replace")
                        .file(replacementPdf)
                        .param("documentName", "Updated 7/12 Extract")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerA.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.documentName").value("Updated 7/12 Extract"))
                .andExpect(jsonPath("$.reviewStatus").value("PENDING"));

        // Verify profile completion reflects personal + contact + farms + crops + docs
        mockMvc.perform(get("/api/farmer/profile")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerA.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.completionBreakdown[?(@.sectionKey=='farms')].complete").value(hasItem(true)))
                .andExpect(jsonPath("$.completionBreakdown[?(@.sectionKey=='crops')].complete").value(hasItem(true)))
                .andExpect(jsonPath("$.completionBreakdown[?(@.sectionKey=='documents')].complete").value(hasItem(true)));
    }

    private FarmerFixture createFarmer(String name, String mobile, String email) {
        User u = new User();
        u.setFullName(name);
        u.setMobileNumber(mobile);
        u.setEmail(email);
        u.setEmailVerified(true);
        u.setPasswordHash("hashed");
        u.setMobileVerified(true);
        u.setIdentityStatus(IdentityStatus.ACTIVE);
        u = userRepository.save(u);

        RoleAccount ra = new RoleAccount();
        ra.setUser(u);
        ra.setRole(UserRole.FARMER);
        ra.setRoleStatus(RoleStatus.ACTIVE);
        ra.setEmail(email);
        ra.setEmailVerified(true);
        ra.setProfileCompleted(false);
        ra = roleAccountRepository.save(ra);

        Farmer f = new Farmer();
        f.setRoleAccount(ra);
        f.setVerificationStatus(VerificationStatus.PENDING);
        f = farmerRepository.save(f);

        String token = jwtService.generateAccessToken(
                u.getId(),
                ra.getId(),
                UserRole.FARMER.name(),
                u.getTokenVersion(),
                authorityResolver.resolveAuthorities(UserRole.FARMER.name())
        );
        return new FarmerFixture(u, ra, f, token);
    }

    private String createBuyerToken(String name, String mobile) {
        User u = new User();
        u.setFullName(name);
        u.setMobileNumber(mobile);
        u.setEmail("buyer.s4." + System.nanoTime() + "@example.com");
        u.setEmailVerified(true);
        u.setPasswordHash("hashed");
        u.setMobileVerified(true);
        u.setIdentityStatus(IdentityStatus.ACTIVE);
        u = userRepository.save(u);

        RoleAccount ra = new RoleAccount();
        ra.setUser(u);
        ra.setRole(UserRole.BUYER);
        ra.setRoleStatus(RoleStatus.ACTIVE);
        ra = roleAccountRepository.save(ra);

        return jwtService.generateAccessToken(
                u.getId(),
                ra.getId(),
                UserRole.BUYER.name(),
                u.getTokenVersion(),
                authorityResolver.resolveAuthorities(UserRole.BUYER.name())
        );
    }

    private record FarmerFixture(User user, RoleAccount roleAccount, Farmer farmer, String token) {
    }
}
