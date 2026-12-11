package com.kisannexus.authentication;

import com.kisannexus.authentication.dto.AddRoleRequest;
import com.kisannexus.authentication.dto.RegisterRequest;
import com.kisannexus.authentication.dto.RegistrationResponse;
import com.kisannexus.authentication.otp.OtpPurpose;
import com.kisannexus.authentication.otp.OtpRepository;
import com.kisannexus.authentication.otp.OtpVerification;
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
    private final OtpRepository otpRepository;
    private final PasswordEncoder passwordEncoder;

// Commented by agent, reason: Extended constructor to inject RoleAccountRepository and role-profile repositories for atomic registration
//     public RegistrationService(
//             UserRepository userRepository,
//             OtpRepository otpRepository,
//             PasswordEncoder passwordEncoder
//     ) {
//         this.userRepository = userRepository;
//         this.otpRepository = otpRepository;
//         this.passwordEncoder = passwordEncoder;
//     }
// End commented by agent

    public RegistrationService(
            UserRepository userRepository,
            RoleAccountRepository roleAccountRepository,
            FarmerRepository farmerRepository,
            BuyerRepository buyerRepository,
            FpoRepository fpoRepository,
            FpoMemberRepository fpoMemberRepository,
            OtpRepository otpRepository,
            PasswordEncoder passwordEncoder
    ) {
        this.userRepository = userRepository;
        this.roleAccountRepository = roleAccountRepository;
        this.farmerRepository = farmerRepository;
        this.buyerRepository = buyerRepository;
        this.fpoRepository = fpoRepository;
        this.fpoMemberRepository = fpoMemberRepository;
        this.otpRepository = otpRepository;
        this.passwordEncoder = passwordEncoder;
    }

// Commented by agent, reason: Replaced single-role User creation with mobile-centred single identity + explicit RoleAccount + atomic role-profile creation
//     @Transactional
//     public User register(RegisterRequest request) {
// 
//         // 1. Prevent duplicate mobile numbers
//         if (userRepository.existsByMobileNumber(request.getMobileNumber())) {
//             throw new IllegalArgumentException(
//                     "Mobile number is already registered"
//             );
//         }
// 
//         // 2. Prevent duplicate email addresses
//         if (request.getEmail() != null
//                 && !request.getEmail().isBlank()
//                 && userRepository.existsByEmail(request.getEmail())) {
// 
//             throw new IllegalArgumentException(
//                     "Email is already registered"
//             );
//         }
// 
//         // 3. Public registration must never create ADMIN users
//         if (request.getRole() == UserRole.ADMIN) {
//             throw new IllegalArgumentException(
//                     "ADMIN registration is not allowed"
//             );
//         }
// 
//         // 4. Confirm mobile OTP was successfully verified
//         OtpVerification verifiedOtp =
//                 otpRepository
//                         .findTopByDestinationAndPurposeAndUsedTrueAndVerifiedAtIsNotNullOrderByCreatedAtDesc(
//                                 request.getMobileNumber(),
//                                 OtpPurpose.MOBILE_REGISTRATION
//                         )
//                         .orElse(null);
// 
//         if (verifiedOtp == null) {
//             throw new IllegalArgumentException(
//                     "Mobile number has not been verified"
//             );
//         }
// 
//         // 5. Create User
//         User user = new User();
// 
//         user.setFullName(request.getFullName());
//         user.setMobileNumber(request.getMobileNumber());
//         user.setEmail(request.getEmail());
//         user.setLocation(request.getLocation());
//         user.setRole(request.getRole());
// 
//         // 6. NEVER store the raw password
//         user.setPasswordHash(
//                 passwordEncoder.encode(request.getPassword())
//         );
// 
//         // 7. Registration defaults
//         user.setActive(true);
//         user.setMobileVerified(true);
//         user.setEmailVerified(false);
// 
//         return userRepository.save(user);
//     }
// End commented by agent

    @Transactional
    public RegistrationResponse register(RegisterRequest request) {
        if (request.getRole() == UserRole.ADMIN) {
            throw new IllegalArgumentException("ADMIN registration is not allowed");
        }

        String normalizedMobile = MobileNumberNormalizer.normalizeToE164(request.getMobileNumber());
        String normalizedEmail = MobileNumberNormalizer.normalizeOptionalEmail(request.getEmail());

        OtpVerification verifiedOtp = findVerifiedMobileOtp(normalizedMobile);
        if (verifiedOtp == null) {
            throw new IllegalArgumentException("Mobile number has not been verified");
        }

        if (normalizedEmail != null && roleAccountRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new IllegalArgumentException("Email is already registered");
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
            user = new User();
            user.setFullName(request.getFullName().trim());
            user.setMobileNumber(normalizedMobile);
            user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
            user.setMobileVerified(true);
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
        }

        return createRoleAccountAndProfile(user, request.getRole(), normalizedEmail, request);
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
        if (!Boolean.TRUE.equals(user.getMobileVerified())) {
            throw new IllegalArgumentException("Mobile number has not been verified");
        }

        String normalizedEmail = MobileNumberNormalizer.normalizeOptionalEmail(request.getEmail());
        if (normalizedEmail != null && roleAccountRepository.existsByEmailIgnoreCase(normalizedEmail)) {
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
            RegisterRequest request
    ) {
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

        return new RegistrationResponse(
                user.getId(),
                roleAccount.getId(),
                profileId,
                user.getFullName(),
                user.getMobileNumber(),
                roleAccount.getEmail(),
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

    private OtpVerification findVerifiedMobileOtp(String normalizedMobile) {
        return otpRepository
                .findTopByDestinationAndPurposeAndUsedTrueAndVerifiedAtIsNotNullOrderByCreatedAtDesc(
                        normalizedMobile,
                        OtpPurpose.MOBILE_REGISTRATION
                )
                .or(() -> otpRepository.findTopByDestinationAndPurposeAndUsedTrueAndVerifiedAtIsNotNullOrderByCreatedAtDesc(
                        normalizedMobile,
                        OtpPurpose.ADD_ROLE
                ))
                .orElse(null);
    }
}