package com.kisannexus.authentication.otp;

public enum OtpPurpose {

    /** @deprecated Mobile OTP is not implemented; rejected by active OTP services. */
    @Deprecated
    MOBILE_REGISTRATION,

    EMAIL_VERIFICATION,

    FORGOT_PASSWORD,

    /** @deprecated Passwordless login OTP bypass is disabled. */
    @Deprecated
    LOGIN,

    ADD_ROLE
}