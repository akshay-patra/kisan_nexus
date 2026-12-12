package com.kisannexus.users;

import com.kisannexus.authorization.DomainIdentityResolver;
import com.kisannexus.buyers.Buyer;
import com.kisannexus.buyers.BuyerRepository;
import com.kisannexus.common.enums.FarmingType;
import com.kisannexus.common.enums.IdentityStatus;
import com.kisannexus.common.enums.RoleStatus;
import com.kisannexus.common.enums.VerificationStatus;
import com.kisannexus.common.i18n.LanguageSupport;
import com.kisannexus.common.storage.PrivateStorageService;
import com.kisannexus.common.util.MobileNumberNormalizer;
import com.kisannexus.farmers.Farmer;
import com.kisannexus.farmers.FarmerRepository;
import com.kisannexus.farmers.FarmerStage4Service;
import com.kisannexus.farmers.dto.FarmerStage4Dtos.ProfileSectionCompletion;
import com.kisannexus.security.AuthenticatedPrincipal;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

@RestController
@RequestMapping("/api")
public class ProfileController {

    private final DomainIdentityResolver domainIdentityResolver;
    private final FarmerRepository farmerRepository;
    private final BuyerRepository buyerRepository;
    private final UserRepository userRepository;
    private final RoleAccountRepository roleAccountRepository;
    private final FarmerStage4Service farmerStage4Service;
    private final PrivateStorageService privateStorageService;

    public ProfileController(
            DomainIdentityResolver domainIdentityResolver,
            FarmerRepository farmerRepository,
            BuyerRepository buyerRepository,
            UserRepository userRepository,
            RoleAccountRepository roleAccountRepository,
            FarmerStage4Service farmerStage4Service,
            PrivateStorageService privateStorageService
    ) {
        this.domainIdentityResolver = domainIdentityResolver;
        this.farmerRepository = farmerRepository;
        this.buyerRepository = buyerRepository;
        this.userRepository = userRepository;
        this.roleAccountRepository = roleAccountRepository;
        this.farmerStage4Service = farmerStage4Service;
        this.privateStorageService = privateStorageService;
    }

    public record FarmerProfileResponse(
            Long farmerId,
            Long roleAccountId,
            Long userId,
            String fullName,
            String mobileNumber,
            boolean mobileVerified,
            String email,
            boolean emailVerified,
            String preferredLanguage,
            LocalDate dateOfBirth,
            String gender,
            boolean hasProfilePhoto,
            String village,
            String taluka,
            String district,
            String state,
            String pinCode,
            String residentialAddress,
            String communicationAddress,
            String contactPreference,
            String farmLocation,
            BigDecimal farmSize,
            String farmSizeUnit,
            FarmingType farmingType,
            VerificationStatus verificationStatus,
            IdentityStatus accountStatus,
            RoleStatus roleStatus,
            Instant memberSince,
            Instant updatedAt,
            boolean profileCompleted,
            int profileCompletionPct,
            List<String> missingProfileFields,
            List<ProfileSectionCompletion> completionBreakdown
    ) {
    }

    public record FarmerProfileUpdateRequest(
            @Size(min = 2, max = 150, message = "Full name must be between 2 and 150 characters")
            String fullName,
            @Email(message = "Please enter a valid email address")
            @Size(max = 255, message = "Email must not exceed 255 characters")
            String email,
            @Size(max = 10, message = "Preferred language code is too long")
            String preferredLanguage,
            @Past(message = "Date of birth must be in the past")
            LocalDate dateOfBirth,
            @Size(max = 30, message = "Gender must not exceed 30 characters")
            String gender,
            @Size(max = 120, message = "Village must not exceed 120 characters")
            String village,
            @Size(max = 120, message = "Taluka must not exceed 120 characters")
            String taluka,
            @Size(max = 120, message = "District must not exceed 120 characters")
            String district,
            @Size(max = 120, message = "State must not exceed 120 characters")
            String state,
            @Pattern(regexp = "^$|^[1-9][0-9]{5}$", message = "PIN code must be a valid 6-digit Indian PIN")
            String pinCode,
            @Size(max = 500, message = "Residential address must not exceed 500 characters")
            String residentialAddress,
            @Size(max = 500, message = "Communication address must not exceed 500 characters")
            String communicationAddress,
            @Pattern(regexp = "^$|(MOBILE|EMAIL|WHATSAPP|ANY)", message = "Invalid contact preference")
            String contactPreference,
            @Size(max = 500, message = "Farm location must not exceed 500 characters")
            String farmLocation,
            @DecimalMin(value = "0.01", message = "Farm size must be positive")
            BigDecimal farmSize,
            @Size(max = 20, message = "Farm size unit must not exceed 20 characters")
            String farmSizeUnit,
            FarmingType farmingType
    ) {
    }

    public record BuyerProfileResponse(
            Long buyerId,
            Long roleAccountId,
            String name,
            String organizationName,
            String deliveryLocation,
            String billingAddress,
            VerificationStatus verificationStatus
    ) {
    }

    public record BuyerProfileUpdateRequest(
            @Size(max = 150, message = "Organization name must not exceed 150 characters")
            String organizationName,
            @Size(max = 500, message = "Delivery location must not exceed 500 characters")
            String deliveryLocation,
            @Size(max = 500, message = "Billing address must not exceed 500 characters")
            String billingAddress
    ) {
    }

    @GetMapping("/farmer/profile")
    @PreAuthorize("hasAuthority('farmer:profile:read')")
    @Transactional(readOnly = true)
    public ResponseEntity<FarmerProfileResponse> getFarmerProfile(
            @AuthenticationPrincipal AuthenticatedPrincipal principal
    ) {
        Farmer farmer = domainIdentityResolver.requireActiveFarmer(principal);
        return ResponseEntity.ok(toFarmerResponse(farmer));
    }

    @PutMapping("/farmer/profile")
    @PreAuthorize("hasAuthority('farmer:profile:update')")
    @Transactional
    public ResponseEntity<FarmerProfileResponse> updateFarmerProfile(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @Valid @RequestBody FarmerProfileUpdateRequest request
    ) {
        Farmer farmer = domainIdentityResolver.requireActiveFarmer(principal);
        RoleAccount roleAccount = farmer.getRoleAccount();
        User user = roleAccount.getUser();

        if (request.fullName() != null) {
            String trimmedName = request.fullName().trim();
            if (trimmedName.length() < 2) {
                throw new IllegalArgumentException("Full name must be at least 2 characters");
            }
            user.setFullName(trimmedName);
        }

        if (request.email() != null) {
            String normalizedEmail = MobileNumberNormalizer.normalizeOptionalEmail(request.email());
            String currentEmail = roleAccount.getEmail() != null ? roleAccount.getEmail() : user.getEmail();
            if (normalizedEmail != null && !normalizedEmail.equalsIgnoreCase(currentEmail)) {
                boolean usedByOtherUser = userRepository.findByEmailIgnoreCase(normalizedEmail)
                        .map(other -> !Objects.equals(other.getId(), user.getId()))
                        .orElse(false);
                boolean usedByOtherRole = roleAccountRepository.findByEmailIgnoreCase(normalizedEmail)
                        .map(other -> !Objects.equals(other.getUser().getId(), user.getId()))
                        .orElse(false);
                if (usedByOtherUser || usedByOtherRole) {
                    throw new IllegalArgumentException("Email address is already registered to another account");
                }
                user.setEmail(normalizedEmail);
                user.setEmailVerified(false);
                roleAccount.setEmail(normalizedEmail);
                roleAccount.setEmailVerified(false);
            }
        }

        if (request.preferredLanguage() != null && !request.preferredLanguage().isBlank()) {
            String normalizedLang = LanguageSupport.normalizeOrNull(request.preferredLanguage());
            if (normalizedLang == null) {
                throw new IllegalArgumentException("Unsupported language preference. Supported: en, hi, mr");
            }
            user.setPreferredLanguage(normalizedLang);
            user.setLanguagePreferenceExplicit(true);
        }

        if (request.dateOfBirth() != null) {
            farmer.setDateOfBirth(request.dateOfBirth());
        }
        if (request.gender() != null) {
            farmer.setGender(trimToNull(request.gender()));
        }
        if (request.village() != null) {
            farmer.setVillage(trimToNull(request.village()));
        }
        if (request.taluka() != null) {
            farmer.setTaluka(trimToNull(request.taluka()));
        }
        if (request.district() != null) {
            farmer.setDistrict(trimToNull(request.district()));
        }
        if (request.state() != null) {
            farmer.setState(trimToNull(request.state()));
        }
        if (request.pinCode() != null) {
            farmer.setPinCode(trimToNull(request.pinCode()));
        }
        if (request.residentialAddress() != null) {
            farmer.setResidentialAddress(trimToNull(request.residentialAddress()));
        }
        if (request.communicationAddress() != null) {
            farmer.setCommunicationAddress(trimToNull(request.communicationAddress()));
        }
        if (request.contactPreference() != null) {
            String pref = trimToNull(request.contactPreference());
            farmer.setContactPreference(pref != null ? pref.toUpperCase(Locale.ROOT) : null);
        }

        if (request.farmLocation() != null) {
            farmer.setFarmLocation(request.farmLocation().trim());
        } else if (request.village() != null || request.district() != null || request.state() != null) {
            String derivedLocation = buildReadableLocation(farmer);
            if (derivedLocation != null && (farmer.getFarmLocation() == null || farmer.getFarmLocation().isBlank())) {
                farmer.setFarmLocation(derivedLocation);
            }
        }

        if (request.farmSize() != null) {
            farmer.setFarmSize(request.farmSize());
        }
        if (request.farmSizeUnit() != null && !request.farmSizeUnit().isBlank()) {
            farmer.setFarmSizeUnit(request.farmSizeUnit().trim().toUpperCase(Locale.ROOT));
        }
        if (request.farmingType() != null) {
            farmer.setFarmingType(request.farmingType());
        }

        userRepository.save(user);
        roleAccountRepository.save(roleAccount);
        farmer = farmerRepository.save(farmer);
        return ResponseEntity.ok(toFarmerResponse(farmer));
    }

    @PostMapping(value = "/farmer/profile/photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('farmer:profile:update')")
    @Transactional
    public ResponseEntity<FarmerProfileResponse> uploadFarmerPhoto(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @RequestPart("file") MultipartFile file
    ) {
        Farmer farmer = domainIdentityResolver.requireActiveFarmer(principal);
        String oldKey = farmer.getProfilePhotoStorageKey();
        PrivateStorageService.StoredFileResult stored = privateStorageService.storeImage(
                file,
                "farmer-" + farmer.getId() + "/avatar"
        );
        farmer.setProfilePhotoStorageKey(stored.storageKey());
        farmer = farmerRepository.save(farmer);
        if (oldKey != null && !oldKey.equals(stored.storageKey())) {
            privateStorageService.deleteIfExists(oldKey);
        }
        return ResponseEntity.ok(toFarmerResponse(farmer));
    }

    @GetMapping("/farmer/profile/photo")
    @PreAuthorize("hasAuthority('farmer:profile:read')")
    @Transactional(readOnly = true)
    public ResponseEntity<byte[]> getFarmerPhoto(
            @AuthenticationPrincipal AuthenticatedPrincipal principal
    ) {
        Farmer farmer = domainIdentityResolver.requireActiveFarmer(principal);
        if (farmer.getProfilePhotoStorageKey() == null || farmer.getProfilePhotoStorageKey().isBlank()) {
            return ResponseEntity.notFound().build();
        }
        byte[] bytes = privateStorageService.loadFileBytes(farmer.getProfilePhotoStorageKey());
        String key = farmer.getProfilePhotoStorageKey().toLowerCase(Locale.ROOT);
        MediaType mediaType = key.endsWith(".png")
                ? MediaType.IMAGE_PNG
                : key.endsWith(".webp")
                ? MediaType.parseMediaType("image/webp")
                : MediaType.IMAGE_JPEG;
        return ResponseEntity.ok()
                .contentType(mediaType)
                .cacheControl(CacheControl.noStore())
                .body(bytes);
    }

    @DeleteMapping("/farmer/profile/photo")
    @PreAuthorize("hasAuthority('farmer:profile:update')")
    @Transactional
    public ResponseEntity<FarmerProfileResponse> deleteFarmerPhoto(
            @AuthenticationPrincipal AuthenticatedPrincipal principal
    ) {
        Farmer farmer = domainIdentityResolver.requireActiveFarmer(principal);
        String oldKey = farmer.getProfilePhotoStorageKey();
        farmer.setProfilePhotoStorageKey(null);
        farmer = farmerRepository.save(farmer);
        privateStorageService.deleteIfExists(oldKey);
        return ResponseEntity.ok(toFarmerResponse(farmer));
    }

    @GetMapping("/buyer/profile")
    @PreAuthorize("hasAuthority('buyer:profile:read')")
    @Transactional(readOnly = true)
    public ResponseEntity<BuyerProfileResponse> getBuyerProfile(
            @AuthenticationPrincipal AuthenticatedPrincipal principal
    ) {
        Buyer buyer = domainIdentityResolver.requireActiveBuyer(principal);
        return ResponseEntity.ok(toBuyerResponse(buyer));
    }

    @PutMapping("/buyer/profile")
    @PreAuthorize("hasAuthority('buyer:profile:update')")
    @Transactional
    public ResponseEntity<BuyerProfileResponse> updateBuyerProfile(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @Valid @RequestBody BuyerProfileUpdateRequest request
    ) {
        Buyer buyer = domainIdentityResolver.requireActiveBuyer(principal);
        if (request.organizationName() != null) {
            buyer.setOrganizationName(request.organizationName().trim());
        }
        if (request.deliveryLocation() != null) {
            buyer.setDeliveryLocation(request.deliveryLocation().trim());
        }
        if (request.billingAddress() != null) {
            buyer.setBillingAddress(request.billingAddress().trim());
        }
        buyer = buyerRepository.save(buyer);
        return ResponseEntity.ok(toBuyerResponse(buyer));
    }

    private FarmerProfileResponse toFarmerResponse(Farmer f) {
        RoleAccount ra = f.getRoleAccount();
        User u = ra.getUser();
        String email = (ra.getEmail() != null && !ra.getEmail().isBlank()) ? ra.getEmail() : u.getEmail();
        FarmerStage4Service.CompletionResult completion = farmerStage4Service.computeProfileCompletion(f);

        return new FarmerProfileResponse(
                f.getId(),
                ra.getId(),
                u.getId(),
                u.getFullName(),
                u.getMobileNumber(),
                Boolean.TRUE.equals(u.getMobileVerified()),
                email,
                Boolean.TRUE.equals(u.getEmailVerified()) || Boolean.TRUE.equals(ra.getEmailVerified()),
                LanguageSupport.normalizeOrDefault(u.getPreferredLanguage()),
                f.getDateOfBirth(),
                f.getGender(),
                f.getProfilePhotoStorageKey() != null && !f.getProfilePhotoStorageKey().isBlank(),
                f.getVillage(),
                f.getTaluka(),
                f.getDistrict(),
                f.getState(),
                f.getPinCode(),
                f.getResidentialAddress(),
                f.getCommunicationAddress(),
                f.getContactPreference(),
                f.getFarmLocation(),
                f.getFarmSize(),
                f.getFarmSizeUnit(),
                f.getFarmingType(),
                f.getVerificationStatus(),
                u.getIdentityStatus(),
                ra.getRoleStatus(),
                f.getCreatedAt(),
                f.getUpdatedAt(),
                completion.completed(),
                completion.overallPct(),
                completion.missingItems(),
                completion.sections()
        );
    }

    private BuyerProfileResponse toBuyerResponse(Buyer b) {
        return new BuyerProfileResponse(
                b.getId(),
                b.getRoleAccount().getId(),
                b.getName(),
                b.getOrganizationName(),
                b.getDeliveryLocation(),
                b.getBillingAddress(),
                b.getVerificationStatus()
        );
    }

    private String trimToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private String buildReadableLocation(Farmer f) {
        List<String> parts = new java.util.ArrayList<>();
        if (f.getVillage() != null && !f.getVillage().isBlank()) parts.add(f.getVillage().trim());
        if (f.getDistrict() != null && !f.getDistrict().isBlank()) parts.add(f.getDistrict().trim());
        if (f.getState() != null && !f.getState().isBlank()) parts.add(f.getState().trim());
        return parts.isEmpty() ? null : String.join(", ", parts);
    }
}
