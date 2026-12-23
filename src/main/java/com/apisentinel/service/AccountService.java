package com.apisentinel.service;

import com.apisentinel.model.*;
import com.apisentinel.repository.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import java.util.Locale;

@Service
public class AccountService {
    private final AccountRepository accounts;
    private final MonitorRepository monitors;
    private final PasswordEncoder encoder;
    private final String legacyEmail;
    private final boolean seedDemo;
    private final boolean registrationEnabled;
    private final String registrationCode;

    public AccountService(AccountRepository accounts, MonitorRepository monitors,
            PasswordEncoder encoder, @Value("${sentinel.legacy-owner-email:}") String legacyEmail,
            @Value("${sentinel.seed-demo:true}") boolean seedDemo,
            @Value("${sentinel.registration-enabled:true}") boolean registrationEnabled,
            @Value("${sentinel.registration-code:}") String registrationCode) {
        this.accounts=accounts; this.monitors=monitors; this.encoder=encoder;
        this.legacyEmail=normalize(legacyEmail); this.seedDemo=seedDemo;
        this.registrationEnabled=registrationEnabled; this.registrationCode=registrationCode;
    }
    public static String normalize(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    public boolean isRegistrationEnabled() { return registrationEnabled; }
    public boolean requiresInvitation() { return !registrationCode.isBlank(); }

    public void verifyRegistration(String supplied) {
        if (!registrationEnabled)
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Registration is disabled");
        if (requiresInvitation() && !MessageDigest.isEqual(registrationCode.getBytes(StandardCharsets.UTF_8),
                (supplied == null ? "" : supplied).getBytes(StandardCharsets.UTF_8)))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Invalid invitation code");
    }

    @Transactional
    public Account register(String name, String email, String password) {
        // Called by the REST controller only after invitation verification.

        String normalized=normalize(email);
        // BCrypt accepts a maximum of 72 UTF-8 bytes; reject longer passwords rather than truncating.
        if (password.length()<10 || password.getBytes(StandardCharsets.UTF_8).length>72)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Use 10–72 UTF-8 bytes for your password");
        if (accounts.findByEmail(normalized).isPresent())
            throw new ResponseStatusException(HttpStatus.CONFLICT,"An account already exists for this email");
        Account account;
        try {
            account=accounts.saveAndFlush(new Account(name.trim(),normalized,encoder.encode(password)));
        } catch(DataIntegrityViolationException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,"An account already exists for this email");
        }
        // Explicit local administrator choice only; no arbitrary account can adopt legacy data.
        int claimed = !legacyEmail.isBlank() && normalized.equals(legacyEmail) ? monitors.claimLegacy(account.id) : 0;
        if (seedDemo && claimed==0) {
            var starter=List.of(new Monitor("Authentication API","demo:healthy"),
                new Monitor("Search API","demo:slow"), new Monitor("Payment API","demo:flaky"),
                new Monitor("Notification API","demo:retry"));
            starter.forEach(m->m.ownerId=account.id);
            monitors.saveAll(starter);
        }
        return account;
    }
}
