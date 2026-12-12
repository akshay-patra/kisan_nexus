package com.kisannexus.authentication.recovery;

import com.kisannexus.authentication.otp.OtpDeliveryException;
import com.kisannexus.authentication.otp.OtpPurpose;
import com.kisannexus.authentication.otp.OtpRepository;
import com.kisannexus.authentication.otp.OtpSender;
import com.kisannexus.authentication.recovery.dto.ForgotPasswordVerifyOtpResponse;
import com.kisannexus.authentication.recovery.dto.ResetPasswordRequest;
import com.kisannexus.common.enums.IdentityStatus;
import com.kisannexus.users.User;
import com.kisannexus.users.UserRepository;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;

@SpringBootTest
@ActiveProfiles("test")
class AccountRecoveryTransactionalRollbackIntegrationTest {

    @Autowired
    private AccountRecoveryService accountRecoveryService;

    @MockitoSpyBean
    private OtpSender otpSender;

    @MockitoSpyBean
    private UserRepository userRepository;

    @Autowired
    private OtpRepository otpRepository;

    @Autowired
    private PasswordResetTokenRepository passwordResetTokenRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void brevoDeliveryFailureRollsBackForgotPasswordOtpRecord() {
        String email = "brevo_fail_" + System.nanoTime() + "@example.com";
        User user = createActiveUser(email);

        doThrow(new OtpDeliveryException("Simulated Brevo outage"))
                .when(otpSender).sendOtp(anyString(), anyString(), any());

        assertThrows(OtpDeliveryException.class,
                () -> accountRecoveryService.requestForgotPassword(user.getEmail(), "203.0.113.10"));

        assertTrue(otpRepository.findTopByDestinationAndPurposeOrderByCreatedAtDesc(
                email, OtpPurpose.FORGOT_PASSWORD).isEmpty());
    }

    @Test
    void databaseFailureDuringPasswordUpdateRollsBackResetTokenConsumption() {
        String email = "tx_fail_" + System.nanoTime() + "@example.com";
        User user = createActiveUser(email);

        accountRecoveryService.requestForgotPassword(user.getEmail(), "203.0.113.11");
        ForgotPasswordVerifyOtpResponse verifyResponse =
                accountRecoveryService.verifyRecoveryOtp(user.getEmail(), "123456", "203.0.113.11");
        String resetToken = verifyResponse.resetToken();

        doThrow(new RuntimeException("Simulated DB write failure"))
                .when(userRepository).updatePasswordAndIncrementTokenVersion(anyLong(), anyString(), any());

        ResetPasswordRequest request = new ResetPasswordRequest();
        request.setResetToken(resetToken);
        request.setNewPassword("RollbackStrongPass123");
        request.setConfirmPassword("RollbackStrongPass123");

        assertThrows(RuntimeException.class,
                () -> accountRecoveryService.resetPassword(request, "203.0.113.11"));

        PasswordResetToken stored = passwordResetTokenRepository.findAll().stream()
                .filter(t -> t.getUser().getId().equals(user.getId()))
                .findFirst()
                .orElseThrow();
        assertNull(stored.getConsumedAt(), "Reset token must remain unconsumed after transaction rollback");
    }

    private User createActiveUser(String email) {
        User u = new User();
        u.setFullName("Rollback Test User");
        u.setMobileNumber("+91" + (9000000000L + (Math.abs(System.nanoTime()) % 900000000L)));
        u.setEmail(email);
        u.setEmailVerified(true);
        u.setMobileVerified(false);
        u.setPasswordHash(passwordEncoder.encode("InitialStrongPass123"));
        u.setIdentityStatus(IdentityStatus.ACTIVE);
        return userRepository.saveAndFlush(u);
    }
}
