package com.kisannexus.authentication;

// Commented by agent, reason: Removed unused DTO and FpoMemberRepository imports from RegistrationServiceTest
// import com.kisannexus.authentication.dto.AddRoleRequest;
// import com.kisannexus.authentication.dto.LoginRequest;
// import com.kisannexus.authentication.dto.LoginResponse;
// End commented by agent
import com.kisannexus.authentication.dto.RegisterRequest;
import com.kisannexus.authentication.dto.RegistrationResponse;
import com.kisannexus.authentication.otp.OtpPurpose;
import com.kisannexus.authentication.otp.OtpRepository;
import com.kisannexus.authentication.otp.OtpVerification;
import com.kisannexus.common.enums.IdentityStatus;
import com.kisannexus.common.enums.UserRole;
import com.kisannexus.farmers.FarmerRepository;
// Commented by agent, reason: Removed unused FpoMemberRepository import (covered in SchemaWorkflowIntegrationTest)
// import com.kisannexus.fpos.FpoMemberRepository;
// End commented by agent
import com.kisannexus.users.RoleAccountRepository;
import com.kisannexus.users.User;
import com.kisannexus.users.UserRepository;

// Commented by agent, reason: Updated RegistrationServiceTest imports for multi-role RoleAccount, Farmer, FpoMember, and Instant OTP verification
// import com.kisannexus.users.UserRepository;
// End commented by agent
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class RegistrationServiceTest {

    @Autowired
    private RegistrationService registrationService;

// Commented by agent, reason: Removed unused authService field (covered in SchemaWorkflowIntegrationTest)
//     @Autowired
//     private AuthService authService;
// End commented by agent

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleAccountRepository roleAccountRepository;

    @Autowired
    private FarmerRepository farmerRepository;

// Commented by agent, reason: Removed unused fpoMemberRepository field (covered in SchemaWorkflowIntegrationTest)
//     @Autowired
//     private FpoMemberRepository fpoMemberRepository;
// End commented by agent

    @Autowired
    private OtpRepository otpRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void shouldRegisterVerifiedFarmer() {

        String mobile = "9876543210";
        String normalizedMobile = "+919876543210";

        OtpVerification verification = new OtpVerification();
// Commented by agent, reason: Normalized OTP destination to E.164 and switched timestamps to Instant
//         verification.setDestination(mobile);
//         verification.setPurpose(OtpPurpose.MOBILE_REGISTRATION);
//         verification.setOtpHash(
//                 passwordEncoder.encode("123456"));
//         verification.setExpiresAt(
//                 java.time.LocalDateTime.now().plusMinutes(5));
//         verification.setAttempts(1);
//         verification.setUsed(true);
//         verification.setVerifiedAt(
//                 java.time.LocalDateTime.now());
// End commented by agent
        verification.setDestination(normalizedMobile);
        verification.setPurpose(OtpPurpose.MOBILE_REGISTRATION);
        verification.setOtpHash(passwordEncoder.encode("123456"));
        verification.setExpiresAt(Instant.now().plus(5, ChronoUnit.MINUTES));
        verification.setAttempts(1);
        verification.setUsed(true);
        verification.setVerifiedAt(Instant.now());

        otpRepository.save(verification);

        RegisterRequest request = new RegisterRequest();

        request.setFullName("Test Farmer");
        request.setMobileNumber(mobile);
        request.setEmail("farmer@test.com");
        request.setPassword("StrongPassword123");
        request.setLocation("Solapur");
        request.setRole(UserRole.FARMER);

// Commented by agent, reason: Updated assertions for RegistrationResponse, RoleAccount, and atomic Farmer profile creation
//         System.out.println(
//                         "TEST USER EXISTS: " +
//                         userRepository.existsByMobileNumber(mobile));
//         
//         
//         User user = registrationService.register(request);
// 
//         assertNotNull(user.getId());
//         assertEquals("Test Farmer", user.getFullName());
//         assertEquals(mobile, user.getMobileNumber());
//         assertEquals(UserRole.FARMER, user.getRole());
// 
//         assertTrue(user.getMobileVerified());
//         assertFalse(user.getEmailVerified());
//         assertTrue(user.getActive());
// 
//         assertNotEquals(
//                 "StrongPassword123",
//                 user.getPasswordHash());
// 
//         assertTrue(
//                 passwordEncoder.matches(
//                         "StrongPassword123",
//                         user.getPasswordHash()));
// End commented by agent
        RegistrationResponse response = registrationService.register(request);

        User user = userRepository.findById(response.getId()).orElseThrow();
        assertNotNull(response.getId());
        assertNotNull(response.getRoleAccountId());
        assertNotNull(response.getProfileId());
        assertEquals("Test Farmer", user.getFullName());
        assertEquals(normalizedMobile, user.getMobileNumber());
        assertEquals(UserRole.FARMER, response.getRole());
        assertTrue(user.getMobileVerified());
        assertEquals(IdentityStatus.ACTIVE, user.getIdentityStatus());
        assertTrue(farmerRepository.findByRoleAccountId(response.getRoleAccountId()).isPresent());
        assertEquals(1, roleAccountRepository.findByUserId(user.getId()).size());
        assertFalse(roleAccountRepository.findById(response.getRoleAccountId()).orElseThrow().getEmailVerified());
        assertNotEquals("StrongPassword123", user.getPasswordHash());
        assertTrue(passwordEncoder.matches("StrongPassword123", user.getPasswordHash()));
    }

    @Test
    void shouldRejectRegistrationWhenMobileIsNotVerified() {

            RegisterRequest request = new RegisterRequest();

            request.setFullName("Unverified Farmer");
            request.setMobileNumber("9999999999");
            request.setEmail("unverified@test.com");
            request.setPassword("StrongPassword123");
            request.setLocation("Solapur");
            request.setRole(UserRole.FARMER);

            IllegalArgumentException exception = assertThrows(
                            IllegalArgumentException.class,
                            () -> registrationService.register(request));

            assertEquals(
                            "Mobile number has not been verified",
                            exception.getMessage());
    }
}