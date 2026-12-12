package com.kisannexus.authentication;

import com.kisannexus.authentication.dto.LoginRequest;
import com.kisannexus.authentication.dto.LoginResponse;
import com.kisannexus.authentication.dto.RegisterRequest;
import com.kisannexus.authentication.otp.OtpPurpose;
import com.kisannexus.authentication.otp.OtpRepository;
import com.kisannexus.authentication.otp.OtpVerification;
import com.kisannexus.common.enums.UserRole;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class AuthSecurityEndpointsTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private RegistrationService registrationService;

    @Autowired
    private AuthService authService;

    @Autowired
    private OtpRepository otpRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private MockMvc mockMvc;

    @BeforeEach
    void setup() {
        this.mockMvc = MockMvcBuilders
                .webAppContextSetup(this.context)
                .apply(springSecurity())
                .build();
    }

    @Test
    void publicAddRoleAndSelectRoleEndpointsMustBeBlockedUntilJwtAuth() throws Exception {
        mockMvc.perform(post("/api/auth/users/1/roles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "role": "BUYER",
                                    "email": "attacker@example.com"
                                }
                                """))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/auth/users/1/roles")
                        .with(user("1").roles("FARMER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "role": "BUYER",
                                    "email": "attacker@example.com"
                                }
                                """))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/auth/select-role")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "userId": 1,
                                    "role": "FARMER"
                                }
                                """))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/auth/select-role")
                        .with(user("1").roles("FARMER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "userId": 1,
                                    "role": "FARMER"
                                }
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    @SuppressWarnings("deprecation")
    void loginMustWorkWithUnverifiedMobileAndMustRejectLoginOtpPasswordlessBypass() {
        String email = "auth.bypass.check@example.com";
        String mobile = "9833001122";
        String e164 = "+919833001122";

        OtpVerification regOtp = new OtpVerification();
        regOtp.setDestination(email);
        regOtp.setPurpose(OtpPurpose.EMAIL_VERIFICATION);
        regOtp.setOtpHash(passwordEncoder.encode("123456"));
        regOtp.setExpiresAt(Instant.now().plus(5, ChronoUnit.MINUTES));
        regOtp.setAttempts(1);
        regOtp.setUsed(true);
        regOtp.setVerifiedAt(Instant.now());
        otpRepository.save(regOtp);

        RegisterRequest registerRequest = new RegisterRequest();
        registerRequest.setFullName("Login Security User");
        registerRequest.setMobileNumber(mobile);
        registerRequest.setEmail(email);
        registerRequest.setPassword("ValidPass123");
        registerRequest.setRole(UserRole.FARMER);
        registrationService.register(registerRequest);

        // Even if a legacy LOGIN OTP record exists, passwordless login must fail
        OtpVerification legacyLoginOtp = new OtpVerification();
        legacyLoginOtp.setDestination(e164);
        legacyLoginOtp.setPurpose(OtpPurpose.LOGIN);
        legacyLoginOtp.setOtpHash(passwordEncoder.encode("123456"));
        legacyLoginOtp.setExpiresAt(Instant.now().plus(5, ChronoUnit.MINUTES));
        legacyLoginOtp.setAttempts(1);
        legacyLoginOtp.setUsed(true);
        legacyLoginOtp.setVerifiedAt(Instant.now());
        otpRepository.save(legacyLoginOtp);

        LoginRequest otpOnlyLogin = new LoginRequest();
        otpOnlyLogin.setIdentifier(mobile);
        otpOnlyLogin.setPassword("");
        assertThrows(BadCredentialsException.class, () -> authService.login(otpOnlyLogin));

        // Valid password succeeds even though mobileVerified is false
        LoginRequest validLogin = new LoginRequest();
        validLogin.setIdentifier(mobile);
        validLogin.setPassword("ValidPass123");
        LoginResponse response = authService.login(validLogin);
        assertEquals(UserRole.FARMER, response.getSelectedRole().role());
        assertTrue(response.getSelectedRole().emailVerified());
        assertEquals(email, response.getSelectedRole().email());
    }
}
