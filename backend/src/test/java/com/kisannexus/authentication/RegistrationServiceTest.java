package com.kisannexus.authentication;

import com.kisannexus.authentication.dto.RegisterRequest;
import com.kisannexus.authentication.dto.RegistrationResponse;
import com.kisannexus.authentication.otp.OtpPurpose;
import com.kisannexus.authentication.otp.OtpRepository;
import com.kisannexus.authentication.otp.OtpVerification;
import com.kisannexus.common.enums.IdentityStatus;
import com.kisannexus.common.enums.UserRole;
import com.kisannexus.farmers.FarmerRepository;
import com.kisannexus.users.RoleAccountRepository;
import com.kisannexus.users.User;
import com.kisannexus.users.UserRepository;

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

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleAccountRepository roleAccountRepository;

    @Autowired
    private FarmerRepository farmerRepository;

    @Autowired
    private OtpRepository otpRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void shouldRegisterVerifiedFarmer() {

        String mobile = "9876543210";
        String normalizedMobile = "+919876543210";

        OtpVerification verification = new OtpVerification();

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