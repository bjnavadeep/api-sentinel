package com.apisentinel;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.http.MediaType;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties={"sentinel.registration-code=integration-test-only-invite-code", "sentinel.initial-delay-ms=3600000", "sentinel.seed-demo=false", "spring.datasource.url=jdbc:h2:mem:register;MODE=MySQL;DB_CLOSE_DELAY=-1"})
@ActiveProfiles("demo")
@AutoConfigureMockMvc
class RegistrationSecurityTest {
    @Autowired MockMvc mvc;
    @Test void invitationAndCsrfAreRequiredAndSecretIsNotDisclosed() throws Exception {
        String body = "{\"name\":\"Test Invite\",\"email\":\"invite@example.com\",\"password\":\"integration-test-password\"}";
        mvc.perform(get("/api/auth/config")).andExpect(status().isOk())
            .andExpect(jsonPath("$.invitationRequired").value(true))
            .andExpect(jsonPath("$.invitationCode").doesNotExist())
            .andExpect(header().exists("Content-Security-Policy"));
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isForbidden());
        mvc.perform(post("/api/auth/register").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isForbidden());
        String invited = body.substring(0,body.length()-1)+",\"invitationCode\":\"integration-test-only-invite-code\"}";
        mvc.perform(post("/api/auth/register").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(invited))
            .andExpect(status().isCreated()).andExpect(jsonPath("$.passwordHash").doesNotExist());
    }
}
