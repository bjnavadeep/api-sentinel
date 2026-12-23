package com.apisentinel.config;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import java.util.Collection;
import java.util.List;

// Authentication contains only identity data; credentials are erased after login.
public class WorkspaceUser implements UserDetails, org.springframework.security.core.CredentialsContainer {
    private final Long id;
    private final String name;
    private final String email;
    private String password;

    public WorkspaceUser(Long id, String name, String email, String password) {
        this.id=id; this.name=name; this.email=email; this.password=password;
    }
    public Long id() { return id; }
    public String name() { return name; }
    @Override public String getUsername() { return email; }
    @Override public String getPassword() { return password; }
    @Override public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_USER"));
    }
    @Override public void eraseCredentials() { password=null; }
}
