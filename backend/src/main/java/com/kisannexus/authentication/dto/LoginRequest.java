package com.kisannexus.authentication.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.NotBlank;

public class LoginRequest {

// Commented by agent, reason: Replaced mobile-only field with generic email/mobile identifier while keeping mobileNumber JSON alias
//     @NotBlank(message = "Mobile number is required")
//     private String mobileNumber;
//
//     private String password;
//
//     public String getMobileNumber() {
//         return mobileNumber;
//     }
//
//     public void setMobileNumber(String mobileNumber) {
//         this.mobileNumber = mobileNumber;
//     }
// End commented by agent
    @NotBlank(message = "Email or mobile number is required")
    @JsonAlias("mobileNumber")
    private String identifier;

    @NotBlank(message = "Password is required")
    private String password;

    public String getIdentifier() {
        return identifier;
    }

    public void setIdentifier(String identifier) {
        this.identifier = identifier;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }
}
