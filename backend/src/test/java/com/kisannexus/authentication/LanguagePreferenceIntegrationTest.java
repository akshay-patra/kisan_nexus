package com.kisannexus.authentication;

import com.kisannexus.common.enums.IdentityStatus;
import com.kisannexus.common.enums.RoleStatus;
import com.kisannexus.common.enums.UserRole;
import com.kisannexus.common.i18n.LanguageSupport;
import com.kisannexus.common.util.MobileNumberNormalizer;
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
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
class LanguagePreferenceIntegrationTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleAccountRepository roleAccountRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private MockMvc mockMvc;

    @BeforeEach
    void setup() {
        this.mockMvc = MockMvcBuilders
                .webAppContextSetup(this.context)
                .apply(springSecurity())
                .build();
        roleAccountRepository.deleteAll();
        userRepository.deleteAll();
    }

    private User createUser(String mobile, String email, String preferredLanguage, boolean explicit) {
        String normalizedMobile = MobileNumberNormalizer.normalizeToE164(mobile);
        User user = new User();
        user.setFullName("Test User");
        user.setMobileNumber(normalizedMobile);
        user.setPasswordHash(passwordEncoder.encode("SecretPass123"));
        user.setIdentityStatus(IdentityStatus.ACTIVE);
        user.setMobileVerified(true);
        user.setPreferredLanguage(preferredLanguage);
        user.setLanguagePreferenceExplicit(explicit);
        user = userRepository.save(user);

        RoleAccount roleAccount = new RoleAccount();
        roleAccount.setUser(user);
        roleAccount.setRole(UserRole.FARMER);
        roleAccount.setRoleStatus(RoleStatus.ACTIVE);
        roleAccount.setEmail(email);
        roleAccount.setEmailVerified(false);
        roleAccount.setProfileCompleted(true);
        roleAccountRepository.save(roleAccount);
        return user;
    }

    private Cookie extractSessionCookie(MvcResult result) {
        Cookie sessionCookie = result.getResponse().getCookie(LanguageSupport.SESSION_COOKIE_NAME);
        assertNotNull(sessionCookie, "Expected KN_SESSION cookie on login response");
        assertTrue(sessionCookie.isHttpOnly(), "KN_SESSION cookie must be HttpOnly");
        return sessionCookie;
    }

    @Test
    void firstLoginWithNoExplicitAccountPreferenceAdoptsValidBrowserCookie() throws Exception {
        createUser("9111111111", "first@test.com", "en", false);

        MvcResult result = mockMvc.perform(post("/api/auth/login")
                .cookie(new Cookie(LanguageSupport.LOCALE_COOKIE_NAME, "hi"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "loginMethod": "mobile",
                          "identifier": "9111111111",
                          "password": "SecretPass123"
                        }
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.preferredLanguage").value("hi"))
                .andExpect(jsonPath("$.languagePreferenceExplicit").value(true))
                .andReturn();

        Cookie localeCookie = result.getResponse().getCookie(LanguageSupport.LOCALE_COOKIE_NAME);
        assertNotNull(localeCookie);
        assertEquals("hi", localeCookie.getValue());

        User updated = userRepository.findByMobileNumber("+919111111111").orElseThrow();
        assertEquals("hi", updated.getPreferredLanguage());
        assertTrue(updated.getLanguagePreferenceExplicit());
    }

    @Test
    void loginRestoresExplicitAccountPreferenceEvenOnCleanDeviceOrClearedCookies() throws Exception {
        createUser("9222222222", "restore@test.com", "mr", true);

        // No NEXT_LOCALE cookie sent (simulates new device / cleared cookies)
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "loginMethod": "email",
                          "identifier": "restore@test.com",
                          "password": "SecretPass123"
                        }
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.preferredLanguage").value("mr"))
                .andReturn();

        Cookie localeCookie = result.getResponse().getCookie(LanguageSupport.LOCALE_COOKIE_NAME);
        assertNotNull(localeCookie);
        assertEquals("mr", localeCookie.getValue());

        // Also ensure explicit English account preference is NOT overwritten by a Hindi browser cookie
        createUser("9333333333", "expliciten@test.com", "en", true);
        mockMvc.perform(post("/api/auth/login")
                .cookie(new Cookie(LanguageSupport.LOCALE_COOKIE_NAME, "hi"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "loginMethod": "mobile",
                          "identifier": "9333333333",
                          "password": "SecretPass123"
                        }
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.preferredLanguage").value("en"));
    }

    @Test
    void authenticatedUserUpdatesLanguageAndSkipsRedundantWrites() throws Exception {
        createUser("9444444444", "update@test.com", "en", false);

        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "identifier": "9444444444",
                          "password": "SecretPass123"
                        }
                        """))
                .andExpect(status().isOk())
                .andReturn();

        Cookie sessionCookie = extractSessionCookie(loginResult);

        // Change to Hindi
        MvcResult updateRes = mockMvc.perform(put("/api/user/language")
                .cookie(sessionCookie)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        { "preferredLanguage": "hi" }
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.preferredLanguage").value("hi"))
                .andExpect(jsonPath("$.updated").value(true))
                .andReturn();

        assertEquals("hi", updateRes.getResponse().getCookie(LanguageSupport.LOCALE_COOKIE_NAME).getValue());

        // Same language again -> skips redundant DB update
        mockMvc.perform(put("/api/user/language")
                .cookie(sessionCookie)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        { "preferredLanguage": "hi" }
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.preferredLanguage").value("hi"))
                .andExpect(jsonPath("$.updated").value(false));

        // Change Hindi -> Marathi
        mockMvc.perform(put("/api/user/language")
                .cookie(sessionCookie)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        { "preferredLanguage": "mr" }
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.preferredLanguage").value("mr"))
                .andExpect(jsonPath("$.updated").value(true));

        User persisted = userRepository.findByMobileNumber("+919444444444").orElseThrow();
        assertEquals("mr", persisted.getPreferredLanguage());
    }

    @Test
    void logoutClearsOnlySessionCookieAndPreservesNextLocaleAndDatabasePreference() throws Exception {
        createUser("9555555555", "logout@test.com", "hi", true);

        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                .cookie(new Cookie(LanguageSupport.LOCALE_COOKIE_NAME, "hi"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "identifier": "9555555555",
                          "password": "SecretPass123"
                        }
                        """))
                .andExpect(status().isOk())
                .andReturn();

        Cookie sessionCookie = extractSessionCookie(loginResult);

        MvcResult logoutResult = mockMvc.perform(post("/api/auth/logout")
                .cookie(sessionCookie, new Cookie(LanguageSupport.LOCALE_COOKIE_NAME, "hi")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andReturn();

        List<String> setCookieHeaders = logoutResult.getResponse().getHeaders(HttpHeaders.SET_COOKIE);
        assertEquals(1, setCookieHeaders.size(), "Logout should only emit session clear cookie");
        assertTrue(setCookieHeaders.get(0).contains(LanguageSupport.SESSION_COOKIE_NAME + "=;"));
        assertTrue(setCookieHeaders.get(0).contains("Max-Age=0"));
        assertFalse(
                setCookieHeaders.stream().anyMatch(h -> h.contains(LanguageSupport.LOCALE_COOKIE_NAME)),
                "Logout must never delete or reset NEXT_LOCALE"
        );

        User persisted = userRepository.findByMobileNumber("+919555555555").orElseThrow();
        assertEquals("hi", persisted.getPreferredLanguage(), "DB preferredLanguage must be preserved after logout");
    }

    @Test
    void rejectsInvalidLanguagesAndUnauthenticatedOrTamperedRequests() throws Exception {
        createUser("9666666666", "sec@test.com", "en", false);

        // Unauthenticated requests -> 401
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(put("/api/user/language")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"preferredLanguage\":\"hi\"}"))
                .andExpect(status().isUnauthorized());

        // Tampered session token -> 401
        mockMvc.perform(put("/api/user/language")
                .cookie(new Cookie(LanguageSupport.SESSION_COOKIE_NAME, "ZmFrZS5wYXlsb2Fk.dGFtcGVyZWQ"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"preferredLanguage\":\"hi\"}"))
                .andExpect(status().isUnauthorized());

        // Valid login + invalid language -> 400 Bad Request
        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "identifier": "9666666666",
                          "password": "SecretPass123"
                        }
                        """))
                .andExpect(status().isOk())
                .andReturn();

        Cookie sessionCookie = extractSessionCookie(loginResult);

        mockMvc.perform(put("/api/user/language")
                .cookie(sessionCookie)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"preferredLanguage\":\"fr\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("Invalid language preference")));

        // Wrong password -> 401
        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "identifier": "9666666666",
                          "password": "WrongPassword"
                        }
                        """))
                .andExpect(status().isUnauthorized());
    }
}
