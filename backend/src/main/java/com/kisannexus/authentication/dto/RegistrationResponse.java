package com.kisannexus.authentication.dto;

import com.kisannexus.common.enums.UserRole;

public class RegistrationResponse {

    private Long id;
    private Long roleAccountId;
    private Long profileId;
    private String fullName;
    private String mobileNumber;
    private String email;
    private UserRole role;
    private String preferredLanguage;
    private String message;

    public RegistrationResponse() {
    }

// Commented by agent, reason: Extended RegistrationResponse with roleAccountId and profileId while preserving constructor signature compatibility
//     public RegistrationResponse(Long id,
//                                 String fullName,
//                                 String mobileNumber,
//                                 String email,
//                                 UserRole role,
//                                 String message) {
//         this.id = id;
//         this.fullName = fullName;
//         this.mobileNumber = mobileNumber;
//         this.email = email;
//         this.role = role;
//         this.message = message;
//     }
// End commented by agent

    public RegistrationResponse(Long id,
                                Long roleAccountId,
                                Long profileId,
                                String fullName,
                                String mobileNumber,
                                String email,
                                UserRole role,
                                String message) {
        this(id, roleAccountId, profileId, fullName, mobileNumber, email, role, "en", message);
    }

    public RegistrationResponse(Long id,
                                String fullName,
                                String mobileNumber,
                                String email,
                                UserRole role,
                                String preferredLanguage,
                                String message) {
        this(id, null, null, fullName, mobileNumber, email, role, preferredLanguage, message);
    }

    public RegistrationResponse(Long id,
                                Long roleAccountId,
                                Long profileId,
                                String fullName,
                                String mobileNumber,
                                String email,
                                UserRole role,
                                String preferredLanguage,
                                String message) {
        this.id = id;
        this.roleAccountId = roleAccountId;
        this.profileId = profileId;
        this.fullName = fullName;
        this.mobileNumber = mobileNumber;
        this.email = email;
        this.role = role;
        this.preferredLanguage = preferredLanguage;
        this.message = message;
    }

    public Long getId() {
        return id;
    }

    public Long getRoleAccountId() {
        return roleAccountId;
    }

    public Long getProfileId() {
        return profileId;
    }

    public String getFullName() {
        return fullName;
    }

    public String getMobileNumber() {
        return mobileNumber;
    }

    public String getEmail() {
        return email;
    }

    public UserRole getRole() {
        return role;
    }

    public String getPreferredLanguage() {
        return preferredLanguage;
    }

    public String getMessage() {
        return message;
    }
}