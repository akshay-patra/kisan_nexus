package com.kisannexus.authentication;

import com.kisannexus.authentication.dto.RegisterRequest;
import com.kisannexus.authentication.dto.RegistrationResponse;
import com.kisannexus.authentication.otp.OtpPurpose;
import com.kisannexus.authentication.otp.OtpRepository;
import com.kisannexus.authentication.otp.OtpVerification;
import com.kisannexus.common.enums.IdentityStatus;
import com.kisannexus.common.enums.UserRole;
import com.kisannexus.farmers.FarmerRepository;
import com.kisannexus.users.RoleAccount;
import com.kisannexus.users.RoleAccountRepository;
import com.kisannexus.users.User;
import com.kisannexus.users.UserRepository;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;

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

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    private void seedVerifiedEmailOtp(String email) {
        OtpVerification verification = new OtpVerification();
        verification.setDestination(email.trim().toLowerCase());
        verification.setPurpose(OtpPurpose.EMAIL_VERIFICATION);
        verification.setOtpHash(passwordEncoder.encode("123456"));
        verification.setExpiresAt(Instant.now().plus(5, ChronoUnit.MINUTES));
        verification.setAttempts(1);
        verification.setUsed(true);
        verification.setVerifiedAt(Instant.now());
        otpRepository.save(verification);
    }

    @Test
    void shouldRegisterVerifiedFarmerWithIdentityEmailAndUnverifiedMobile() {

        String mobile = "9876543210";
        String normalizedMobile = "+919876543210";
        String email = "Farmer.One@Test.com";

        seedVerifiedEmailOtp(email);

        RegisterRequest request = new RegisterRequest();

        request.setFullName("Test Farmer");
        request.setMobileNumber(mobile);
        request.setEmail(email);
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
        assertEquals("farmer.one@test.com", user.getEmail());
        assertEquals("farmer.one@test.com", response.getEmail());
        assertTrue(user.getEmailVerified());
        assertEquals(UserRole.FARMER, response.getRole());
        assertFalse(user.getMobileVerified());
        assertEquals(IdentityStatus.ACTIVE, user.getIdentityStatus());
        assertTrue(farmerRepository.findByRoleAccountId(response.getRoleAccountId()).isPresent());
        List<RoleAccount> roleAccounts = roleAccountRepository.findByUserId(user.getId());
        assertEquals(1, roleAccounts.size());
        assertNull(roleAccounts.get(0).getEmail());
        assertNotEquals("StrongPassword123", user.getPasswordHash());
        assertTrue(passwordEncoder.matches("StrongPassword123", user.getPasswordHash()));
    }

    @Test
    void shouldRejectRegistrationWhenEmailIsNotVerified() {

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
                            "Email address has not been verified",
                            exception.getMessage());
    }

    @Test
    void shouldRequireMandatoryEmailOnRegisterRequest() {
        RegisterRequest request = new RegisterRequest();
        request.setFullName("No Email Farmer");
        request.setMobileNumber("9876543299");
        request.setEmail("  ");
        request.setPassword("StrongPassword123");
        request.setRole(UserRole.FARMER);

        Set<ConstraintViolation<RegisterRequest>> violations = validator.validate(request);
        assertFalse(violations.isEmpty());
        assertThrows(IllegalArgumentException.class, () -> registrationService.register(request));
    }

    @Test
    void shouldPreventVerifiedEmailOtpReplayAcrossRegistrations() {
        String email = "replay@test.com";
        seedVerifiedEmailOtp(email);

        RegisterRequest first = new RegisterRequest();
        first.setFullName("First User");
        first.setMobileNumber("9811111111");
        first.setEmail(email);
        first.setPassword("StrongPassword123");
        first.setRole(UserRole.FARMER);
        registrationService.register(first);

        RegisterRequest secondRole = new RegisterRequest();
        secondRole.setFullName("First User");
        secondRole.setMobileNumber("9811111111");
        secondRole.setEmail(email);
        secondRole.setPassword("StrongPassword123");
        secondRole.setRole(UserRole.BUYER);

        assertThrows(IllegalArgumentException.class, () -> registrationService.register(secondRole));
    }

    @Test
    void shouldRejectAdminSelfRegistration() {
        seedVerifiedEmailOtp("admin@test.com");

        RegisterRequest adminReq = new RegisterRequest();
        adminReq.setFullName("Blocked Admin");
        adminReq.setMobileNumber("9811111112");
        adminReq.setEmail("admin@test.com");
        adminReq.setPassword("StrongPassword123");
        adminReq.setRole(UserRole.ADMIN);

        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> registrationService.register(adminReq)
        );
        assertEquals("ADMIN registration is not allowed", ex.getMessage());
    }

    @Test
    void shouldAllowMultipleRolesToShareSameIdentityEmailWithoutDuplicatingRoleAccountEmail() {
        String mobile = "9811111113";
        String email = "shared.identity@test.com";

        seedVerifiedEmailOtp(email);
        RegisterRequest farmerReq = new RegisterRequest();
        farmerReq.setFullName("Multi Role User");
        farmerReq.setMobileNumber(mobile);
        farmerReq.setEmail(email);
        farmerReq.setPassword("StrongPassword123");
        farmerReq.setRole(UserRole.FARMER);
        RegistrationResponse farmerRes = registrationService.register(farmerReq);

        seedVerifiedEmailOtp(email);
        RegisterRequest buyerReq = new RegisterRequest();
        buyerReq.setFullName("Multi Role User");
        buyerReq.setMobileNumber(mobile);
        buyerReq.setEmail(email.toUpperCase());
        buyerReq.setPassword("StrongPassword123");
        buyerReq.setRole(UserRole.BUYER);
        RegistrationResponse buyerRes = registrationService.register(buyerReq);

        assertEquals(farmerRes.getId(), buyerRes.getId());
        assertNotEquals(farmerRes.getRoleAccountId(), buyerRes.getRoleAccountId());
        assertEquals(email, farmerRes.getEmail());
        assertEquals(email, buyerRes.getEmail());

        List<RoleAccount> accounts = roleAccountRepository.findByUserId(farmerRes.getId());
        assertEquals(2, accounts.size());
        assertTrue(accounts.stream().allMatch(ra -> ra.getEmail() == null));
    }
}