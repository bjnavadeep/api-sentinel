package com.apisentinel.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.beans.factory.annotation.Value;
import jakarta.annotation.PostConstruct;

@Configuration
@Profile("production")
public class ProductionGuard {
    @Value("${spring.datasource.url}") private String databaseUrl;
    @Value("${spring.datasource.username}") private String databaseUser;
    @Value("${spring.datasource.password:}") private String databasePassword;
    @Value("${sentinel.registration-enabled}") private boolean registrationEnabled;
    @Value("${sentinel.registration-code:}") private String registrationCode;
    @Value("${sentinel.legacy-owner-email:}") private String legacyOwner;
    @Value("${server.servlet.session.cookie.secure:false}") private boolean secureCookie;

    @PostConstruct
    void validate() {
        if (!databaseUrl.startsWith("jdbc:mysql:") || databaseUser.isBlank()
            || databaseUser.equalsIgnoreCase("root") || databasePassword.isBlank()) {
            throw new IllegalStateException("Production requires MySQL and a dedicated non-root database user with a password.");
        }
        if (registrationEnabled && registrationCode.strip().length() < 24) {
            throw new IllegalStateException("Production registration requires a private invitation code of at least 24 characters, or must be disabled.");
        }
        if (!legacyOwner.isBlank() || !secureCookie) {
            throw new IllegalStateException("Production requires secure cookies and disables legacy-data adoption.");
        }
    }
}
