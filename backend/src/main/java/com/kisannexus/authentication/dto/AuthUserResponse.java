package com.kisannexus.authentication.dto;

import com.kisannexus.common.enums.UserRole;

public class AuthUserResponse {

    private Long id;
    private String fullName;
    private String mobileNumber;
    private String email;
    private String location;
    private UserRole role;
    private String preferredLanguage;
    private boolean languagePreferenceExplicit;

    public AuthUserResponse() {
    }

    public AuthUserResponse(
            Long id,
            String fullName,
            String mobileNumber,
            String email,
            String location,
            UserRole role,
            String preferredLanguage,
            boolean languagePreferenceExplicit
    ) {
        this.id = id;
        this.fullName = fullName;
        this.mobileNumber = mobileNumber;
        this.email = email;
        this.location = location;
        this.role = role;
        this.preferredLanguage = preferredLanguage;
        this.languagePreferenceExplicit = languagePreferenceExplicit;
    }

    public Long getId() {
        return id;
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

    public String getLocation() {
        return location;
    }

    public UserRole getRole() {
        return role;
    }

    public String getPreferredLanguage() {
        return preferredLanguage;
    }

    public boolean isLanguagePreferenceExplicit() {
        return languagePreferenceExplicit;
    }
}
