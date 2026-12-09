package com.kisannexus.users.dto;

public class UserLanguageResponse {

    private String preferredLanguage;
    private boolean updated;

    public UserLanguageResponse() {
    }

    public UserLanguageResponse(String preferredLanguage, boolean updated) {
        this.preferredLanguage = preferredLanguage;
        this.updated = updated;
    }

    public String getPreferredLanguage() {
        return preferredLanguage;
    }

    public boolean isUpdated() {
        return updated;
    }
}
