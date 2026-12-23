package com.apisentinel.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name="sentinel_accounts", uniqueConstraints=@UniqueConstraint(name="uk_account_email", columnNames="email"))
public class Account {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY)
    public Long id;
    @Column(nullable=false, length=80)
    public String name;
    @Column(nullable=false, length=190)
    public String email;
    @Column(nullable=false, length=100)
    public String passwordHash;
    @Column(nullable=false)
    public Instant createdAt=Instant.now();

    public Account() {}
    public Account(String name, String email, String hash) {
        this.name=name; this.email=email; this.passwordHash=hash;
    }
}
