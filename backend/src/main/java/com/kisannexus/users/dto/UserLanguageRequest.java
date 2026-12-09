package com.kisannexus.users.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public class UserLanguageRequest {

    @NotBlank(message = "Preferred language is required")
    @Pattern(regexp = "^(en|hi|mr)$", message = "Invalid language preference. Supported values: en, hi, mr")
    private String preferredLanguage;

    public UserLanguageRequest() {
    }

    public String getPreferredLanguage() {
        return preferredLanguage;
    }

    public void setPreferredLanguage(String preferredLanguage) {
        this.preferredLanguage = preferredLanguage;
    }
}
