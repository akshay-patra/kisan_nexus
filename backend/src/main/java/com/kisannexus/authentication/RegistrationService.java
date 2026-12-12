package com.kisannexus.authentication;

import com.kisannexus.authentication.dto.AddRoleRequest;
import com.kisannexus.authentication.dto.RegisterRequest;
import com.kisannexus.authentication.dto.RegistrationResponse;
import com.kisannexus.authentication.otp.OtpPurpose;
import com.kisannexus.authentication.otp.OtpService;
import com.kisannexus.buyers.Buyer;
import com.kisannexus.buyers.BuyerRepository;
import com.kisannexus.common.enums.*;
import com.kisannexus.common.i18n.LanguageSupport;
import com.kisannexus.common.util.MobileNumberNormalizer;
import com.kisannexus.farmers.Farmer;
import com.kisannexus.farmers.FarmerRepository;
import com.kisannexus.fpos.Fpo;
import com.kisannexus.fpos.FpoMember;
import com.kisannexus.fpos.FpoMemberRepository;
import com.kisannexus.fpos.FpoRepository;
import com.kisannexus.security.PasswordPolicyValidator;
import com.kisannexus.users.RoleAccount;
import com.kisannexus.users.RoleAccountRepository;
import com.kisannexus.users.User;
import com.kisannexus.users.UserRepository;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RegistrationService {

    private final UserRepository userRepository;
    private final RoleAccountRepository roleAccountRepository;
    private final FarmerRepository farmerRepository;
    private final BuyerRepository buyerRepository;
    private final FpoRepository fpoRepository;
    private final FpoMemberRepository fpoMemberRepository;
    private final OtpService otpService;
    private final PasswordEncoder passwordEncoder;
    private final PasswordPolicyValidator passwordPolicyValidator;

    public RegistrationService(
            UserRepository userRepository,
            RoleAccountRepository roleAccountRepository,
            FarmerRepository farmerRepository,
            BuyerRepository buyerRepository,
            FpoRepository fpoRepository,
            FpoMemberRepository fpoMemberRepository,
            OtpService otpService,
            PasswordEncoder passwordEncoder,
            PasswordPolicyValidator passwordPolicyValidator) {
        this.userRepository = userRepository;
        this.roleAccountRepository = roleAccountRepository;
        this.farmerRepository = farmerRepository;
        this.buyerRepository = buyerRepository;
        this.fpoRepository = fpoRepository;
        this.fpoMemberRepository = fpoMemberRepository;
        this.otpService = otpService;
        this.passwordEncoder = passwordEncoder;
        this.passwordPolicyValidator = passwordPolicyValidator;
    }

    @Transactional
    public RegistrationResponse register(RegisterRequest request) {
        if (request.getRole() == UserRole.ADMIN) {
            throw new IllegalArgumentException("ADMIN registration is not allowed");
        }
        passwordPolicyValidator.validate(request.getPassword());

        String normalizedMobile = MobileNumberNormalizer.normalizeToE164(request.getMobileNumber());
        String normalizedEmail = MobileNumberNormalizer.normalizeOptionalEmail(request.getEmail());

        if (normalizedEmail == null) {
            throw new IllegalArgumentException("Email is required");
        }

        String requestedLanguage = request.getPreferredLanguage();
        String normalizedLanguage = LanguageSupport.DEFAULT_LANGUAGE;
        boolean explicitLanguage = false;
        if (requestedLanguage != null && !requestedLanguage.isBlank()) {
            normalizedLanguage = LanguageSupport.normalizeOrNull(requestedLanguage);
            if (normalizedLanguage == null) {
                throw new IllegalArgumentException(
                        "Invalid language preference. Supported values: en, hi, mr"
                );
            }
            explicitLanguage = true;
        }

        User user = userRepository.findByMobileNumber(normalizedMobile).orElse(null);
        if (user == null) {
            if (userRepository.existsByEmailIgnoreCase(normalizedEmail)
                    || roleAccountRepository.existsByEmailIgnoreCase(normalizedEmail)) {
                throw new IllegalArgumentException("Email is already registered");
            }

            otpService.consumeVerifiedOtp(normalizedEmail, OtpPurpose.EMAIL_VERIFICATION);

            user = new User();
            user.setFullName(request.getFullName().trim());
            user.setMobileNumber(normalizedMobile);
            user.setEmail(normalizedEmail);
            user.setEmailVerified(true);
            user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
            user.setMobileVerified(false);
            user.setIdentityStatus(IdentityStatus.ACTIVE);
            user.setPreferredLanguage(normalizedLanguage);
            user.setLanguagePreferenceExplicit(explicitLanguage);
            user = userRepository.save(user);
        } else {
            if (user.getIdentityStatus() != IdentityStatus.ACTIVE) {
                throw new IllegalArgumentException("Identity is not active");
            }
            if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
                throw new IllegalArgumentException("Invalid credentials for existing mobile identity");
            }
            if (explicitLanguage && !Boolean.TRUE.equals(user.getLanguagePreferenceExplicit())) {
                user.setPreferredLanguage(normalizedLanguage);
                user.setLanguagePreferenceExplicit(true);
                user = userRepository.save(user);
            }
            if (roleAccountRepository.existsByUserIdAndRole(user.getId(), request.getRole())) {
                throw new IllegalArgumentException(
                        "Role " + request.getRole() + " is already created for this mobile identity");
            }
            if (user.getEmail() != null) {
                if (!user.getEmail().equalsIgnoreCase(normalizedEmail)) {
                    throw new IllegalArgumentException("Email does not match the registered identity email");
                }
                otpService.consumeVerifiedOtp(normalizedEmail, OtpPurpose.EMAIL_VERIFICATION);
            } else {
                if (userRepository.existsByEmailIgnoreCase(normalizedEmail)
                        || roleAccountRepository.existsByEmailIgnoreCase(normalizedEmail)) {
                    throw new IllegalArgumentException("Email is already registered");
                }
                otpService.consumeVerifiedOtp(normalizedEmail, OtpPurpose.EMAIL_VERIFICATION);
                user.setEmail(normalizedEmail);
                user.setEmailVerified(true);
                user = userRepository.save(user);
            }
        }

        return createRoleAccountAndProfile(user, request.getRole(), null, request);
    }

    @Transactional
    public RegistrationResponse addRole(Long userId, AddRoleRequest request) {
        if (request.getRole() == UserRole.ADMIN) {
            throw new IllegalArgumentException("ADMIN registration is not allowed");
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("User identity not found"));
        if (user.getIdentityStatus() != IdentityStatus.ACTIVE) {
            throw new IllegalArgumentException("User identity is not active");
        }

        if (!Boolean.TRUE.equals(user.getEmailVerified())) {
            throw new IllegalArgumentException("Identity email has not been verified");
        }

        String normalizedEmail = MobileNumberNormalizer.normalizeOptionalEmail(request.getEmail());
        if (normalizedEmail != null
                && (userRepository.existsByEmailIgnoreCase(normalizedEmail)
                        || roleAccountRepository.existsByEmailIgnoreCase(normalizedEmail))) {
            throw new IllegalArgumentException("Email is already registered");
        }

        RegisterRequest profileProxy = new RegisterRequest();
        profileProxy.setFullName(user.getFullName());
        profileProxy.setLocation(request.getLocation());
        profileProxy.setFarmSize(request.getFarmSize());
        profileProxy.setFarmSizeUnit(request.getFarmSizeUnit());
        profileProxy.setFarmingType(request.getFarmingType());
        profileProxy.setBuyerType(request.getBuyerType());
        profileProxy.setOrganizationName(request.getOrganizationName());
        profileProxy.setBillingAddress(request.getBillingAddress());
        profileProxy.setFpoName(request.getFpoName());
        profileProxy.setFpoRegistrationNumber(request.getFpoRegistrationNumber());
        profileProxy.setOperatingArea(request.getOperatingArea());

        return createRoleAccountAndProfile(user, request.getRole(), normalizedEmail, profileProxy);
    }

    private RegistrationResponse createRoleAccountAndProfile(
            User user,
            UserRole role,
            String normalizedEmail,
            RegisterRequest request) {
        if (roleAccountRepository.existsByUserIdAndRole(user.getId(), role)) {
            throw new IllegalArgumentException("Role " + role + " is already created for this mobile identity");
        }

        RoleAccount roleAccount = new RoleAccount();
        roleAccount.setUser(user);
        roleAccount.setRole(role);
        roleAccount.setRoleStatus(RoleStatus.ACTIVE);
        roleAccount.setEmail(normalizedEmail);
        roleAccount.setEmailVerified(false);
        roleAccount.setProfileCompleted(true);
        roleAccount = roleAccountRepository.save(roleAccount);

        Long profileId = createProfileForRole(user, roleAccount, request);

        String responseEmail = roleAccount.getEmail() != null ? roleAccount.getEmail() : user.getEmail();
        return new RegistrationResponse(
                user.getId(),
                roleAccount.getId(),
                profileId,
                user.getFullName(),
                user.getMobileNumber(),
                responseEmail,
                roleAccount.getRole(),
                LanguageSupport.normalizeOrDefault(user.getPreferredLanguage()),
                "Registration successful"
        );
    }

    private Long createProfileForRole(User user, RoleAccount roleAccount, RegisterRequest request) {
        return switch (roleAccount.getRole()) {
            case FARMER -> {
                Farmer farmer = new Farmer();
                farmer.setRoleAccount(roleAccount);
                farmer.setFarmLocation(request.getLocation());
                farmer.setFarmSize(request.getFarmSize());
                farmer.setFarmSizeUnit(request.getFarmSizeUnit() != null ? request.getFarmSizeUnit() : "ACRE");
                farmer.setFarmingType(request.getFarmingType());
                farmer.setVerificationStatus(VerificationStatus.PENDING);
                yield farmerRepository.save(farmer).getId();
            }
            case BUYER -> {
                Buyer buyer = new Buyer();
                buyer.setRoleAccount(roleAccount);
                buyer.setName(user.getFullName());
                buyer.setBuyerType(request.getBuyerType());
                buyer.setOrganizationName(request.getOrganizationName());
                buyer.setBillingAddress(request.getBillingAddress());
                buyer.setDeliveryLocation(request.getLocation());
                buyer.setVerificationStatus(VerificationStatus.PENDING);
                yield buyerRepository.save(buyer).getId();
            }
            case FPO -> {
                String fpoName = request.getFpoName();
                if (fpoName == null || fpoName.isBlank()) {
                    throw new IllegalArgumentException("FPO name is required for FPO registration");
                }
                String regNumber = request.getFpoRegistrationNumber();
                if (regNumber != null && !regNumber.isBlank()) {
                    regNumber = regNumber.trim();
                    if (fpoRepository.existsByRegistrationNumber(regNumber)) {
                        throw new IllegalArgumentException("FPO registration number already exists");
                    }
                } else {
                    regNumber = null;
                }

                Fpo fpo = new Fpo();
                fpo.setFpoName(fpoName.trim());
                fpo.setRegistrationNumber(regNumber);
                fpo.setLocation(request.getLocation());
                fpo.setOperatingArea(request.getOperatingArea());
                fpo.setVerificationStatus(VerificationStatus.PENDING);
                fpo = fpoRepository.save(fpo);

                FpoMember adminMember = new FpoMember();
                adminMember.setFpo(fpo);
                adminMember.setRoleAccount(roleAccount);
                adminMember.setMembershipRole(FpoMembershipRole.ADMIN);
                adminMember.setMembershipStatus(MembershipStatus.ACTIVE);
                fpoMemberRepository.save(adminMember);

                yield fpo.getId();
            }
            case ADMIN -> throw new IllegalArgumentException("ADMIN registration is not allowed");
        };
    }

}