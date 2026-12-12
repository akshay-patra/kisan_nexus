package com.kisannexus.platform;

import com.kisannexus.common.enums.*;
import com.kisannexus.fpos.Fpo;
import com.kisannexus.fpos.FpoMember;
import com.kisannexus.fpos.FpoMemberRepository;
import com.kisannexus.fpos.FpoRepository;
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
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.ObjectMapper;

import static org.hamcrest.Matchers.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class Stage10PlatformIntegrationTest {

    @Autowired private WebApplicationContext context;
    @Autowired private UserRepository userRepository;
    @Autowired private RoleAccountRepository roleAccountRepository;
    @Autowired private FpoRepository fpoRepository;
    @Autowired private FpoMemberRepository fpoMemberRepository;
    @Autowired private JwtService jwtService;
    @Autowired private AuthorityResolver authorityResolver;
    @Autowired private ObjectMapper objectMapper;

    private MockMvc mockMvc;

    @BeforeEach
    void setup() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Test
    void fpoHybridNetworkIsolationCollaborationRevocationAndAdminOverview() throws Exception {
        User uA = createUser("FPO Admin A", "+919600001111", "fpoa@example.com");
        RoleAccount raA = createRoleAccount(uA, UserRole.FPO);
        Fpo fpoA = createFpo("Sahyadri FPO A", "REG-FPO-A", "Nashik, MH");
        addFpoMember(fpoA, raA, FpoMembershipRole.ADMIN);

        User uB = createUser("FPO Admin B", "+919600002222", "fpob@example.com");
        RoleAccount raB = createRoleAccount(uB, UserRole.FPO);
        Fpo fpoB = createFpo("Godavari FPO B", "REG-FPO-B", "Jalna, MH");
        addFpoMember(fpoB, raB, FpoMembershipRole.ADMIN);

        User adminUser = createUser("Platform Admin", "+919600003333", "admin10@example.com");
        RoleAccount adminRa = createRoleAccount(adminUser, UserRole.ADMIN);

        String tokA = tokenFor(uA, raA);
        String tokB = tokenFor(uB, raB);
        String tokAdmin = tokenFor(adminUser, adminRa);

        // 1. FPO A publishes both PRIVATE and COLLABORATORS_ONLY opportunities
        mockMvc.perform(post("/api/fpo/network/opportunities")
                        .header("Authorization", "Bearer " + tokA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"opportunityType":"SURPLUS_SUPPLY","cropName":"Nashik Onion","quantity":100,"unit":"QUINTAL","targetPrice":2100,"visibility":"COLLABORATORS_ONLY"}
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/fpo/network/opportunities")
                        .header("Authorization", "Bearer " + tokA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"opportunityType":"SURPLUS_SUPPLY","cropName":"Private Stock","quantity":50,"unit":"QUINTAL","visibility":"PRIVATE"}
                                """))
                .andExpect(status().isCreated());

        // Before collaboration is active, FPO B sees 0 opportunities from FPO A
        mockMvc.perform(get("/api/fpo/network/opportunities")
                        .header("Authorization", "Bearer " + tokB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        // 2. FPO A requests collaboration with FPO B
        MvcResult colRes = mockMvc.perform(post("/api/fpo/network/collaborations")
                        .header("Authorization", "Bearer " + tokA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"partnerFpoId":%d,"shareSupplyVisibility":true,"shareProcurementDemand":true,"requestNote":"Seasonal onion collaboration"}
                                """.formatted(fpoB.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andReturn();
        long collabId = objectMapper.readTree(colRes.getResponse().getContentAsString()).get("id").asLong();

        // Requester A cannot self-accept (403)
        mockMvc.perform(post("/api/fpo/network/collaborations/" + collabId + "/respond")
                        .header("Authorization", "Bearer " + tokA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"accept":true,"responseNote":"Self accept"}
                                """))
                .andExpect(status().isForbidden());

        // Partner B accepts -> ACTIVE
        mockMvc.perform(post("/api/fpo/network/collaborations/" + collabId + "/respond")
                        .header("Authorization", "Bearer " + tokB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"accept":true,"responseNote":"Welcome"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        // Now FPO B sees ONLY the COLLABORATORS_ONLY item, NEVER the PRIVATE item
        mockMvc.perform(get("/api/fpo/network/opportunities")
                        .header("Authorization", "Bearer " + tokB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].cropName").value("Nashik Onion"));

        // Cross-FPO profile write rejected (403)
        mockMvc.perform(put("/api/fpo/" + fpoA.getId())
                        .header("Authorization", "Bearer " + tokB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fpoName":"Hijacked Name"}
                                """))
                .andExpect(status().isForbidden());

        // 3. FPO B revokes collaboration -> visibility cuts off immediately
        mockMvc.perform(post("/api/fpo/network/collaborations/" + collabId + "/revoke")
                        .header("Authorization", "Bearer " + tokB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REVOKED"));

        mockMvc.perform(get("/api/fpo/network/opportunities")
                        .header("Authorization", "Bearer " + tokB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        // 4. Admin overview returns live counts (non-admin blocked 403)
        mockMvc.perform(get("/api/admin/overview")
                        .header("Authorization", "Bearer " + tokA))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/admin/overview")
                        .header("Authorization", "Bearer " + tokAdmin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fposCount").value(greaterThanOrEqualTo(2)))
                .andExpect(jsonPath("$.totalUsers").value(greaterThanOrEqualTo(3)));
    }

    private User createUser(String name, String mobile, String email) {
        User u = new User();
        u.setFullName(name);
        u.setMobileNumber(mobile);
        u.setEmail(email);
        u.setEmailVerified(true);
        u.setMobileVerified(true);
        u.setPasswordHash("{noop}Pass#123456");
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

    private Fpo createFpo(String name, String reg, String loc) {
        Fpo f = new Fpo();
        f.setFpoName(name);
        f.setRegistrationNumber(reg);
        f.setLocation(loc);
        f.setOperatingArea(loc);
        f.setVerificationStatus(VerificationStatus.VERIFIED);
        return fpoRepository.save(f);
    }

    private void addFpoMember(Fpo fpo, RoleAccount ra, FpoMembershipRole role) {
        FpoMember m = new FpoMember();
        m.setFpo(fpo);
        m.setRoleAccount(ra);
        m.setMembershipRole(role);
        m.setMembershipStatus(MembershipStatus.ACTIVE);
        fpoMemberRepository.save(m);
    }

    private String tokenFor(User u, RoleAccount ra) {
        return jwtService.generateAccessToken(
                u.getId(), ra.getId(), ra.getRole().name(), u.getTokenVersion(),
                authorityResolver.resolveAuthorities(ra.getRole().name()));
    }
}
