package com.kisannexus.authentication.otp;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.test.web.client.match.MockRestRequestMatchers;
import org.springframework.test.web.servlet.result.MockMvcResultMatchers;
import org.springframework.web.client.RestClient;
import org.springframework.web.context.WebApplicationContext;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withBadRequest;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("prod")
class ProductionOtpProfileTest {

    @Autowired
    private ApplicationContext applicationContext;

    @Autowired
    private OtpRepository otpRepository;

    @Autowired
    private WebApplicationContext webApplicationContext;

    private MockMvc mockMvc;

    @BeforeEach
    void setup() {
        this.mockMvc = MockMvcBuilders
                .webAppContextSetup(this.webApplicationContext)
                .apply(springSecurity())
                .build();
    }

    @Test
    void demoOtpBeansMustNotActivateInProductionProfile() {
        assertTrue(applicationContext.getBeansOfType(DemoOtpService.class).isEmpty());
        assertTrue(applicationContext.getBeansOfType(DevTestOtpSender.class).isEmpty());
        assertEquals(1, applicationContext.getBeansOfType(ProductionOtpService.class).size());
        assertEquals(1, applicationContext.getBeansOfType(TransactionalEmailOtpSender.class).size());
    }

    @Test
    void missingProductionEmailCredentialsFailSafelyWithoutStoringOrExposingDemoOtp() throws Exception {
        String email = "prod.unconfigured@example.com";
        String json = """
                {
                    "destination": "prod.unconfigured@example.com",
                    "purpose": "EMAIL_VERIFICATION"
                }
                """;

        mockMvc.perform(post("/api/auth/otp/send")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isServiceUnavailable())
                .andExpect(MockMvcResultMatchers.content().string(not(containsString("123456"))));

        // Transaction must have rolled back; no pending or verified OTP should exist
        assertTrue(
                otpRepository.findTopByDestinationAndPurposeAndUsedFalseOrderByCreatedAtDesc(
                        email,
                        OtpPurpose.EMAIL_VERIFICATION
                ).isEmpty()
        );

        String verifyDemoJson = """
                {
                    "destination": "prod.unconfigured@example.com",
                    "otp": "123456",
                    "purpose": "EMAIL_VERIFICATION"
                }
                """;
        mockMvc.perform(post("/api/auth/otp/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(verifyDemoJson))
                .andExpect(status().isBadRequest())
                .andExpect(MockMvcResultMatchers.jsonPath("$.success").value(false));
    }

    @Test
    void transactionalEmailSenderUsesBrevoApiFormatAndApiKeyHeader() {
        EmailOtpProperties props = new EmailOtpProperties();
        props.setEmailProviderType("brevo");
        props.setEmailProviderUrl("https://api.brevo.com/v3/smtp/email");
        props.setEmailProviderApiKey("xkeysib-test-secret-key");
        props.setEmailFrom("kisannexus.official@gmail.com");
        props.setEmailFromName("Kisan Nexus");
        props.setExpiryMinutes(5);

        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        TransactionalEmailOtpSender sender = new TransactionalEmailOtpSender(props, builder);

        server.expect(MockRestRequestMatchers.requestTo("https://api.brevo.com/v3/smtp/email"))
                .andExpect(MockRestRequestMatchers.method(HttpMethod.POST))
                .andExpect(MockRestRequestMatchers.header("api-key", "xkeysib-test-secret-key"))
                .andExpect(MockRestRequestMatchers.jsonPath("$.sender.email").value("kisannexus.official@gmail.com"))
                .andExpect(MockRestRequestMatchers.jsonPath("$.sender.name").value("Kisan Nexus"))
                .andExpect(MockRestRequestMatchers.jsonPath("$.to[0].email").value("farmer@example.com"))
                .andExpect(MockRestRequestMatchers.jsonPath("$.textContent", containsString("654321")))
                .andExpect(MockRestRequestMatchers.jsonPath("$.htmlContent", containsString("654321")))
                .andRespond(withSuccess());

        sender.sendOtp("farmer@example.com", "654321", OtpPurpose.EMAIL_VERIFICATION);
        server.verify();
    }

    @Test
    void transactionalEmailSenderThrowsOtpDeliveryExceptionOnProviderErrorResponse() {
        EmailOtpProperties props = new EmailOtpProperties();
        props.setEmailProviderType("brevo");
        props.setEmailProviderUrl("https://api.brevo.com/v3/smtp/email");
        props.setEmailProviderApiKey("xkeysib-invalid-key");
        props.setEmailFrom("kisannexus.official@gmail.com");

        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        TransactionalEmailOtpSender sender = new TransactionalEmailOtpSender(props, builder);

        server.expect(MockRestRequestMatchers.requestTo("https://api.brevo.com/v3/smtp/email"))
                .andExpect(MockRestRequestMatchers.method(HttpMethod.POST))
                .andRespond(withBadRequest());

        assertThrows(
                OtpDeliveryException.class,
                () -> sender.sendOtp("farmer@example.com", "654321", OtpPurpose.FORGOT_PASSWORD)
        );
        server.verify();
    }
}
