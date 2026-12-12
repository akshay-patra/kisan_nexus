package com.kisannexus.authentication.otp;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
class OtpControllerTest {

    @Autowired
    private WebApplicationContext context;

    private MockMvc mockMvc;

    @BeforeEach
    void setup() {
        this.mockMvc = MockMvcBuilders.webAppContextSetup(this.context).build();
    }

    @Test
    void shouldSendOtp() throws Exception {
        String json = """
                {
                    "destination": "ctrl1@example.com",
                    "purpose": "EMAIL_VERIFICATION"
                }
                """;

        mockMvc.perform(post("/api/auth/otp/send")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(content().string(not(containsString("123456"))));
    }

    @Test
    void shouldVerifyCorrectOtp() throws Exception {
        String sendJson = """
                {
                    "destination": "ctrl2@example.com",
                    "purpose": "EMAIL_VERIFICATION"
                }
                """;

        mockMvc.perform(post("/api/auth/otp/send")
                .contentType(MediaType.APPLICATION_JSON)
                .content(sendJson))
                .andExpect(status().isOk());

        String verifyJson = """
                {
                    "destination": "ctrl2@example.com",
                    "otp": "123456",
                    "purpose": "EMAIL_VERIFICATION"
                }
                """;

        mockMvc.perform(post("/api/auth/otp/verify")
                .contentType(MediaType.APPLICATION_JSON)
                .content(verifyJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    void shouldRejectWrongOtp() throws Exception {
        String json = """
                {
                    "destination": "ctrl1@example.com",
                    "otp": "999999",
                    "purpose": "EMAIL_VERIFICATION"
                }
                """;

        mockMvc.perform(post("/api/auth/otp/verify")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void shouldResendOtpAndEnforceCooldown() throws Exception {
        String json = """
                {
                    "destination": "ctrl3@example.com",
                    "purpose": "FORGOT_PASSWORD"
                }
                """;

        mockMvc.perform(post("/api/auth/otp/resend")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        mockMvc.perform(post("/api/auth/otp/resend")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    void shouldRejectInvalidOtpFormat() throws Exception {
        String json = """
                {
                    "destination": "ctrl1@example.com",
                    "otp": "123",
                    "purpose": "EMAIL_VERIFICATION"
                }
                """;

        mockMvc.perform(post("/api/auth/otp/verify")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectMissingDestination() throws Exception {
        String json = """
                {
                    "purpose": "EMAIL_VERIFICATION"
                }
                """;

        mockMvc.perform(post("/api/auth/otp/send")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectMissingPurpose() throws Exception {
        String json = """
                {
                    "destination": "ctrl1@example.com"
                }
                """;

        mockMvc.perform(post("/api/auth/otp/send")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectInvalidPurpose() throws Exception {
        String json = "{\"destination\":\"ctrl1@example.com\",\"purpose\":\"INVALID\"}";

        mockMvc.perform(post("/api/auth/otp/send")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json))
                .andExpect(status().isBadRequest());
    }
}
