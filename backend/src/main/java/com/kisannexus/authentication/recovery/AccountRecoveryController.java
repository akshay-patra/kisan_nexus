package com.kisannexus.authentication.recovery;

import com.kisannexus.authentication.recovery.dto.ForgotPasswordRequest;
import com.kisannexus.authentication.recovery.dto.ForgotPasswordResponse;
import com.kisannexus.authentication.recovery.dto.ForgotPasswordVerifyOtpRequest;
import com.kisannexus.authentication.recovery.dto.ForgotPasswordVerifyOtpResponse;
import com.kisannexus.authentication.recovery.dto.ResetPasswordRequest;
import com.kisannexus.authentication.recovery.dto.ResetPasswordResponse;
import com.kisannexus.security.ClientIpResolver;
import com.kisannexus.security.RefreshCookieService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Exposes public account-recovery endpoints with non-enumerating responses,
 * single-use reset tokens, and refresh-cookie clearance upon password reset.
 */
@RestController
@RequestMapping("/api/auth")
public class AccountRecoveryController {

    private final AccountRecoveryService accountRecoveryService;
    private final ClientIpResolver clientIpResolver;
    private final RefreshCookieService refreshCookieService;

    public AccountRecoveryController(
            AccountRecoveryService accountRecoveryService,
            ClientIpResolver clientIpResolver,
            RefreshCookieService refreshCookieService
    ) {
        this.accountRecoveryService = accountRecoveryService;
        this.clientIpResolver = clientIpResolver;
        this.refreshCookieService = refreshCookieService;
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<ForgotPasswordResponse> forgotPassword(
            @Valid @RequestBody ForgotPasswordRequest request,
            HttpServletRequest httpRequest
    ) {
        String clientIp = clientIpResolver.resolveClientIp(httpRequest);
        return ResponseEntity.ok(accountRecoveryService.requestForgotPassword(request.getEmail(), clientIp));
    }

    @PostMapping("/forgot-password/verify-otp")
    public ResponseEntity<ForgotPasswordVerifyOtpResponse> verifyForgotPasswordOtp(
            @Valid @RequestBody ForgotPasswordVerifyOtpRequest request,
            HttpServletRequest httpRequest
    ) {
        String clientIp = clientIpResolver.resolveClientIp(httpRequest);
        return ResponseEntity.ok(
                accountRecoveryService.verifyRecoveryOtp(request.getEmail(), request.getOtp(), clientIp)
        );
    }

    @PostMapping("/reset-password")
    public ResponseEntity<ResetPasswordResponse> resetPassword(
            @Valid @RequestBody ResetPasswordRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse
    ) {
        String clientIp = clientIpResolver.resolveClientIp(httpRequest);
        ResetPasswordResponse response = accountRecoveryService.resetPassword(request, clientIp);
        httpResponse.addHeader(HttpHeaders.SET_COOKIE, refreshCookieService.clearRefreshCookie().toString());
        return ResponseEntity.ok(response);
    }
}
