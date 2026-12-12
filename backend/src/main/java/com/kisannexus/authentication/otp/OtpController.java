package com.kisannexus.authentication.otp;

import com.kisannexus.authentication.otp.dto.OtpResponse;
import com.kisannexus.authentication.otp.dto.ResendOtpRequest;
import com.kisannexus.authentication.otp.dto.SendOtpRequest;
import com.kisannexus.authentication.otp.dto.VerifyOtpRequest;
import com.kisannexus.security.AccountRecoveryProperties;
import com.kisannexus.security.ClientIpResolver;
import com.kisannexus.security.RateLimitService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth/otp")
public class OtpController {

    private final OtpService otpService;
    private final RateLimitService rateLimitService;
    private final ClientIpResolver clientIpResolver;
    private final AccountRecoveryProperties recoveryProperties;

    public OtpController(
            OtpService otpService,
            RateLimitService rateLimitService,
            ClientIpResolver clientIpResolver,
            AccountRecoveryProperties recoveryProperties
    ) {
        this.otpService = otpService;
        this.rateLimitService = rateLimitService;
        this.clientIpResolver = clientIpResolver;
        this.recoveryProperties = recoveryProperties;
    }

    @PostMapping("/send")
    public ResponseEntity<OtpResponse> sendOtp(
            @Valid @RequestBody SendOtpRequest request,
            HttpServletRequest httpRequest
    ) {
        rateLimitService.checkAndConsumeAttempt(
                "OTP_SEND_IP",
                clientIpResolver.resolveClientIp(httpRequest),
                recoveryProperties.getOtpSendMaxPerIpPerHour(),
                3600L
        );
        otpService.sendOtp(request.getDestination(), request.getPurpose());
        return ResponseEntity.ok(new OtpResponse(true, "If the destination is eligible, a verification code has been sent"));
    }

    @PostMapping("/verify")
    public ResponseEntity<OtpResponse> verifyOtp(
            @Valid @RequestBody VerifyOtpRequest request,
            HttpServletRequest httpRequest
    ) {
        if (request.getPurpose() == OtpPurpose.FORGOT_PASSWORD) {
            throw new IllegalArgumentException("Use /api/auth/forgot-password/verify-otp to verify password recovery OTPs");
        }
        rateLimitService.checkAndConsumeAttempt(
                "OTP_VERIFY_IP",
                clientIpResolver.resolveClientIp(httpRequest),
                recoveryProperties.getOtpSendMaxPerIpPerHour(),
                900L
        );
        boolean verified = otpService.verifyOtp(
                request.getDestination(),
                request.getOtp(),
                request.getPurpose()
        );

        if (verified) {
            return ResponseEntity.ok(new OtpResponse(true, "OTP verified successfully"));
        } else {
            return ResponseEntity.badRequest().body(new OtpResponse(false, "Invalid or expired OTP"));
        }
    }

    @PostMapping("/resend")
    public ResponseEntity<OtpResponse> resendOtp(
            @Valid @RequestBody ResendOtpRequest request,
            HttpServletRequest httpRequest
    ) {
        rateLimitService.checkAndConsumeAttempt(
                "OTP_SEND_IP",
                clientIpResolver.resolveClientIp(httpRequest),
                recoveryProperties.getOtpSendMaxPerIpPerHour(),
                3600L
        );
        otpService.resendOtp(request.getDestination(), request.getPurpose());
        return ResponseEntity.ok(new OtpResponse(true, "If the destination is eligible, a new verification code has been sent"));
    }
}
