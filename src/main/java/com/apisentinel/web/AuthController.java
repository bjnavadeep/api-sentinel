package com.apisentinel.web;

import com.apisentinel.config.WorkspaceUser;
import com.apisentinel.service.AccountService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AccountService accounts;
    public AuthController(AccountService accounts) { this.accounts=accounts; }

    public record RegisterRequest(@NotBlank @Size(max=80) String name,
        @NotBlank @Email @Size(max=190) String email, @NotBlank @Size(min=10,max=72) String password, @Size(max=256) String invitationCode) {}
    public record Profile(Long id,String name,String email) {}
    public record Token(String token,String headerName) {}
    public record RegistrationConfig(boolean enabled, boolean invitationRequired) {}

    @GetMapping("/config")
    public RegistrationConfig registrationConfig() {
        return new RegistrationConfig(accounts.isRegistrationEnabled(), accounts.requiresInvitation());
    }

    @GetMapping("/csrf")
    public Token csrf(CsrfToken csrf) { return new Token(csrf.getToken(),csrf.getHeaderName()); }

    @GetMapping("/me")
    public Profile me(@AuthenticationPrincipal WorkspaceUser user) {
        return new Profile(user.id(),user.name(),user.getUsername());
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public Profile register(@Valid @RequestBody RegisterRequest request) {
        accounts.verifyRegistration(request.invitationCode());
        var account=accounts.register(request.name(),request.email(),request.password());
        return new Profile(account.id,account.name,account.email);
    }
}
