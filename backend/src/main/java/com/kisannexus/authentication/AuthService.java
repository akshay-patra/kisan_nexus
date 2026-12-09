package com.kisannexus.authentication;

import com.kisannexus.authentication.dto.LoginRequest;
import com.kisannexus.authentication.dto.LoginResponse;
import com.kisannexus.authentication.dto.SelectRoleRequest;
import com.kisannexus.authentication.otp.OtpPurpose;
import com.kisannexus.authentication.otp.OtpRepository;
import com.kisannexus.common.enums.IdentityStatus;
import com.kisannexus.common.enums.RoleStatus;
import com.kisannexus.common.util.MobileNumberNormalizer;
import com.kisannexus.users.RoleAccount;
import com.kisannexus.users.RoleAccountRepository;
import com.kisannexus.users.User;
import com.kisannexus.users.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Authenticates mobile identities and resolves active RoleAccounts without offering uncreated roles.
 */
@Service
public class AuthService {

    private final UserRepository userRepository;
    private final RoleAccountRepository roleAccountRepository;
    private final OtpRepository otpRepository;
    private final PasswordEncoder passwordEncoder;

    public AuthService(
            UserRepository userRepository,
            RoleAccountRepository roleAccountRepository,
            OtpRepository otpRepository,
            PasswordEncoder passwordEncoder
    ) {
        this.userRepository = userRepository;
        this.roleAccountRepository = roleAccountRepository;
        this.otpRepository = otpRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        String normalizedMobile = MobileNumberNormalizer.normalizeToE164(request.getMobileNumber());
        User user = userRepository.findByMobileNumber(normalizedMobile)
                .orElseThrow(() -> new IllegalArgumentException("Invalid mobile number or credentials"));

        if (user.getIdentityStatus() != IdentityStatus.ACTIVE) {
            throw new IllegalArgumentException("User identity is not active");
        }
        if (!Boolean.TRUE.equals(user.getMobileVerified())) {
            throw new IllegalArgumentException("Mobile number has not been verified");
        }

        boolean passwordValid = request.getPassword() != null
                && !request.getPassword().isBlank()
                && passwordEncoder.matches(request.getPassword(), user.getPasswordHash());
        boolean otpValid = otpRepository
                .findTopByDestinationAndPurposeAndUsedTrueAndVerifiedAtIsNotNullOrderByCreatedAtDesc(
                        normalizedMobile,
                        OtpPurpose.LOGIN
                )
                .isPresent();

        if (!passwordValid && !otpValid) {
            throw new IllegalArgumentException("Invalid credentials or unverified login OTP");
        }

        List<LoginResponse.RoleAccountSummary> activeRoles = roleAccountRepository
                .findByUserIdAndRoleStatus(user.getId(), RoleStatus.ACTIVE)
                .stream()
                .map(this::toSummary)
                .toList();

        if (activeRoles.isEmpty()) {
            return new LoginResponse(
                    user.getId(),
                    user.getFullName(),
                    user.getMobileNumber(),
                    false,
                    true,
                    null,
                    List.of(),
                    "No active role accounts found; create or reactivate a role"
            );
        }

        if (activeRoles.size() == 1) {
            return new LoginResponse(
                    user.getId(),
                    user.getFullName(),
                    user.getMobileNumber(),
                    false,
                    false,
                    activeRoles.get(0),
                    activeRoles,
                    "Login successful"
            );
        }

        return new LoginResponse(
                user.getId(),
                user.getFullName(),
                user.getMobileNumber(),
                true,
                false,
                null,
                activeRoles,
                "Select an active role to continue"
        );
    }

    @Transactional(readOnly = true)
    public LoginResponse.RoleAccountSummary verifyAndSelectRole(SelectRoleRequest request) {
        User user = userRepository.findById(request.getUserId())
                .orElseThrow(() -> new IllegalArgumentException("User identity not found"));
        if (user.getIdentityStatus() != IdentityStatus.ACTIVE) {
            throw new IllegalArgumentException("User identity is not active");
        }

        RoleAccount roleAccount = roleAccountRepository.findByUserIdAndRole(user.getId(), request.getRole())
                .orElseThrow(() -> new IllegalArgumentException("Role account does not exist for this user"));
        if (roleAccount.getRoleStatus() != RoleStatus.ACTIVE) {
            throw new IllegalArgumentException("Selected role account is not active");
        }

        return toSummary(roleAccount);
    }

    private LoginResponse.RoleAccountSummary toSummary(RoleAccount ra) {
        return new LoginResponse.RoleAccountSummary(
                ra.getId(),
                ra.getRole(),
                ra.getEmail(),
                Boolean.TRUE.equals(ra.getEmailVerified()),
                Boolean.TRUE.equals(ra.getProfileCompleted())
        );
    }
}
