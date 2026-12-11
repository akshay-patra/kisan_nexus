package com.kisannexus.authentication.dto;

import jakarta.validation.constraints.Size;

public class LoginRequest {

    @Size(max = 20, message = "Login method is too long")
    private String loginMethod;

    @Size(max = 255, message = "Identifier must not exceed 255 characters")
    private String identifier;

    @Size(max = 20, message = "Mobile number must not exceed 20 characters")
    private String mobileNumber;

    @Size(max = 100, message = "Password must not exceed 100 characters")
    private String password;

    @Size(max = 10, message = "Browser language is too long")
    private String browserLanguage;

    public LoginRequest() {
    }

    public String getLoginMethod() {
        return loginMethod;
    }

    public void setLoginMethod(String loginMethod) {
        this.loginMethod = loginMethod;
    }

    public String getIdentifier() {
        return identifier;
    }

    public void setIdentifier(String identifier) {
        this.identifier = identifier;
    }

    public String getMobileNumber() {
        return mobileNumber;
    }

    public void setMobileNumber(String mobileNumber) {
        this.mobileNumber = mobileNumber;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }
    public String getBrowserLanguage() {
        return browserLanguage;
    }

    public void setBrowserLanguage(String browserLanguage) {
        this.browserLanguage = browserLanguage;
    }
}
