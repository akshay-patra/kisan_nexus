package com.kisannexus.supply;

import com.kisannexus.common.enums.*;
import com.kisannexus.farmers.*;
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

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import static org.hamcrest.Matchers.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class SupplyStage5IntegrationTest {

    @Autowired private WebApplicationContext context;
    @Autowired private UserRepository userRepository;
    @Autowired private RoleAccountRepository roleAccountRepository;
    @Autowired private FarmerRepository farmerRepository;
    @Autowired private FarmerFarmRepository farmRepository;
    @Autowired private FarmerCropRepository cropRepository;
    @Autowired private ProductRepository productRepository;
    @Autowired private CaptureSessionRepository captureSessionRepository;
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
    void verifiedHarvestCaptureSupplyLifecycleSecurityAndValidation() throws Exception {
        FarmerFixture farmerA = createFarmer("Farmer A S5", "+919700000101");
        FarmerFixture farmerB = createFarmer("Farmer B S5", "+919700000102");
        String adminToken = createAdminToken("Admin S5", "+919700000103");

        Product product = new Product();
        product.setName("S5-Tomato-" + System.nanoTime());
        product.setCategory("Vegetables");
        product.setBaseUnit(QuantityUnit.KG);
        product.setActive(true);
        product = productRepository.save(product);

        FarmerFarm farm = new FarmerFarm();
        farm.setFarmer(farmerA.farmer());
        farm.setFarmName("North Ridge Farm");
        farm.setVillage("Barshi");
        farm.setDistrict("Solapur");
        farm.setState("Maharashtra");
        farm.setTotalArea(new BigDecimal("4.00"));
        farm.setOwnershipType("OWNED");
        farm = farmRepository.save(farm);

        FarmerCrop crop = new FarmerCrop();
        crop.setFarmer(farmerA.farmer());
        crop.setFarm(farm);
        crop.setProduct(product);
        crop.setCropName(product.getName());
        crop.setCropVariety("Abhinav");
        crop.setPlotReference("Plot-2");
        crop.setSeason("KHARIF");
        crop.setSowingDate(LocalDate.now().minusDays(60));
        crop.setExpectedHarvestDate(LocalDate.now());
        crop.setCropStatus("ACTIVE");
        crop = cropRepository.save(crop);

        // 1. Create supply as DRAFT linked to farm & crop
        MvcResult createRes = mockMvc.perform(post("/api/farmer/supply-portal")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerA.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "cropId": %d,
                                  "farmId": %d,
                                  "quantityAvailable": 250.000,
                                  "unit": "KG",
                                  "expectedPricePerUnit": 26.50,
                                  "quality": "A",
                                  "packagingDetails": "25 kg ventilated crates",
                                  "description": "Fresh morning harvest",
                                  "availableFrom": "%s",
                                  "availableUntil": "%s",
                                  "saveAsDraft": true
                                }
                                """.formatted(crop.getId(), farm.getId(), LocalDate.now(), LocalDate.now().plusDays(14))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.verificationStatus").value("NOT_SUBMITTED"))
                .andExpect(jsonPath("$.farmId").value(farm.getId()))
                .andExpect(jsonPath("$.cropId").value(crop.getId()))
                .andReturn();
        long listingId = objectMapper.readTree(createRes.getResponse().getContentAsString()).get("id").asLong();

        // Cross-farmer access rejected
        mockMvc.perform(get("/api/farmer/supply-portal/" + listingId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerB.token()))
                .andExpect(status().isForbidden());

        // 2. Expired capture session rejected
        MvcResult expiredSessRes = mockMvc.perform(post("/api/farmer/supply-portal/capture-sessions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerA.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"supplyListingId\":" + listingId + "}"))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode expiredSessJson = objectMapper.readTree(expiredSessRes.getResponse().getContentAsString());
        String expiredToken = expiredSessJson.get("sessionToken").asString();
        String expiredNonce = expiredSessJson.get("challengeNonce").asString();
        CaptureSession expSession = captureSessionRepository
                .findBySessionTokenAndFarmerId(expiredToken, farmerA.farmer().getId())
                .orElseThrow();
        expSession.setExpiresAt(Instant.now().minusSeconds(60));
        captureSessionRepository.save(expSession);

        byte[] jpegBytes = new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0x00, 0x10, 0x4A, 0x46};
        MockMultipartFile validJpg = new MockMultipartFile("files", "harvest1.jpg", "image/jpeg", jpegBytes);

        mockMvc.perform(multipart("/api/farmer/supply-portal/" + listingId + "/evidence")
                        .file(validJpg)
                        .param("sessionToken", expiredToken)
                        .param("challengeNonce", expiredNonce)
                        .param("evidenceSource", "CAMERA_CAPTURE")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerA.token()))
                .andExpect(status().isBadRequest());

        // 3. Valid capture session + camera capture + GPS evidence
        MvcResult sessRes = mockMvc.perform(post("/api/farmer/supply-portal/capture-sessions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerA.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"supplyListingId\":" + listingId + "}"))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode sessJson = objectMapper.readTree(sessRes.getResponse().getContentAsString());
        String sessionToken = sessJson.get("sessionToken").asString();
        String challengeNonce = sessJson.get("challengeNonce").asString();

        // Invalid non-image rejected
        MockMultipartFile fakeImg = new MockMultipartFile("files", "bad.txt", "text/plain", "hello".getBytes());
        mockMvc.perform(multipart("/api/farmer/supply-portal/" + listingId + "/evidence")
                        .file(fakeImg)
                        .param("sessionToken", sessionToken)
                        .param("challengeNonce", challengeNonce)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerA.token()))
                .andExpect(status().isBadRequest());

        // Submit valid camera JPG + GPS
        MvcResult evRes = mockMvc.perform(multipart("/api/farmer/supply-portal/" + listingId + "/evidence")
                        .file(validJpg)
                        .param("sessionToken", sessionToken)
                        .param("challengeNonce", challengeNonce)
                        .param("evidenceSource", "CAMERA_CAPTURE")
                        .param("latitude", "18.2345")
                        .param("longitude", "75.6789")
                        .param("accuracyMeters", "14")
                        .param("locationSource", "BROWSER_GPS")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerA.token()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.supply.status").value("PENDING_VERIFICATION"))
                .andExpect(jsonPath("$.supply.verificationStatus").value("EVIDENCE_SUBMITTED"))
                .andExpect(jsonPath("$.supply.trustSignals.cameraCaptureEvidenceRecorded").value(true))
                .andExpect(jsonPath("$.supply.trustSignals.locationEvidenceRecorded").value(true))
                .andExpect(jsonPath("$.supply.trustSignals.qualityPhysicallyInspected").value(false))
                .andReturn();
        JsonNode evJson = objectMapper.readTree(evRes.getResponse().getContentAsString());
        long imageId = evJson.get("supply").get("images").get(0).get("id").asLong();

        // Owner downloads evidence image; Farmer B gets 403
        mockMvc.perform(get("/api/farmer/supply-portal/" + listingId + "/images/" + imageId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerA.token()))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_JPEG));
        mockMvc.perform(get("/api/farmer/supply-portal/" + listingId + "/images/" + imageId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerB.token()))
                .andExpect(status().isForbidden());

        // 4. Duplicate SHA-256 image rejected on fresh capture session
        MvcResult sess2Res = mockMvc.perform(post("/api/farmer/supply-portal/capture-sessions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerA.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"supplyListingId\":" + listingId + "}"))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode sess2Json = objectMapper.readTree(sess2Res.getResponse().getContentAsString());
        String session2Token = sess2Json.get("sessionToken").asString();
        String session2Nonce = sess2Json.get("challengeNonce").asString();

        mockMvc.perform(multipart("/api/farmer/supply-portal/" + listingId + "/evidence")
                        .file(validJpg)
                        .param("sessionToken", session2Token)
                        .param("challengeNonce", session2Nonce)
                        .param("evidenceSource", "CAMERA_CAPTURE")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerA.token()))
                .andExpect(status().isBadRequest());

        // 5. Farmer cannot invoke admin verify endpoint
        mockMvc.perform(patch("/api/admin/supply/" + listingId + "/verify")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerA.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"verificationStatus\":\"EVIDENCE_ACCEPTED\"}"))
                .andExpect(status().isForbidden());

        // Admin approves verification & physical inspection -> listing becomes AVAILABLE
        mockMvc.perform(patch("/api/admin/supply/" + listingId + "/verify")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "verificationStatus": "EVIDENCE_ACCEPTED",
                                  "inspectionStatus": "PASSED",
                                  "gradeObserved": "A",
                                  "remarks": "Verified crate quality and farm capture"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("AVAILABLE"))
                .andExpect(jsonPath("$.verificationStatus").value("EVIDENCE_ACCEPTED"))
                .andExpect(jsonPath("$.inspectionStatus").value("PASSED"))
                .andExpect(jsonPath("$.trustSignals.qualityPhysicallyInspected").value(true));

        // 6. Invalid status transition (AVAILABLE -> SOLD directly) rejected
        mockMvc.perform(patch("/api/farmer/supply-portal/" + listingId + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerA.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetStatus\":\"SOLD\"}"))
                .andExpect(status().isBadRequest());

        // Pause and resume work with status history recorded
        mockMvc.perform(patch("/api/farmer/supply-portal/" + listingId + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerA.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetStatus\":\"PAUSED\",\"reason\":\"Harvest paused for rain\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAUSED"));

        mockMvc.perform(patch("/api/farmer/supply-portal/" + listingId + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerA.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetStatus\":\"AVAILABLE\",\"reason\":\"Resumed listing\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("AVAILABLE"))
                .andExpect(jsonPath("$.statusHistory", hasSize(greaterThanOrEqualTo(4))));

        // Material price update resets EVIDENCE_ACCEPTED -> UNDER_REVIEW
        mockMvc.perform(put("/api/farmer/supply-portal/" + listingId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerA.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"expectedPricePerUnit\": 30.00}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verificationStatus").value("UNDER_REVIEW"));

        // Public marketplace exposes only approximate location, never GPS coordinates
        mockMvc.perform(get("/api/marketplace/supply")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerA.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id==" + listingId + ")].latitude").isEmpty())
                .andExpect(jsonPath("$[?(@.id==" + listingId + ")].longitude").isEmpty());

        // Unreserved listing with capture session, image, GPS, and status history can be cleanly deleted
        mockMvc.perform(delete("/api/farmer/supply-portal/" + listingId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerA.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").exists());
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
        f.setFarmLocation("Solapur");
        f.setVerificationStatus(VerificationStatus.PENDING);
        f = farmerRepository.save(f);

        String token = jwtService.generateAccessToken(
                u.getId(), ra.getId(), UserRole.FARMER.name(), u.getTokenVersion(),
                authorityResolver.resolveAuthorities(UserRole.FARMER.name()));
        return new FarmerFixture(u, ra, f, token);
    }

    private String createAdminToken(String name, String mobile) {
        User u = new User();
        u.setFullName(name);
        u.setMobileNumber(mobile);
        u.setEmail("admin.s5." + System.nanoTime() + "@example.com");
        u.setEmailVerified(true);
        u.setPasswordHash("hashed");
        u.setMobileVerified(true);
        u.setIdentityStatus(IdentityStatus.ACTIVE);
        u = userRepository.save(u);

        RoleAccount ra = new RoleAccount();
        ra.setUser(u);
        ra.setRole(UserRole.ADMIN);
        ra.setRoleStatus(RoleStatus.ACTIVE);
        ra = roleAccountRepository.save(ra);

        return jwtService.generateAccessToken(
                u.getId(), ra.getId(), UserRole.ADMIN.name(), u.getTokenVersion(),
                authorityResolver.resolveAuthorities(UserRole.ADMIN.name()));
    }

    private record FarmerFixture(User user, RoleAccount roleAccount, Farmer farmer, String token) {
    }
}
