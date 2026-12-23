package com.teleconsult.auth.account.model;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/** Compte utilisateur persiste (table users). */
@Entity
@Table(name = "users")
public class UserAccount {

  @Id private UUID id;

  @Column(nullable = false, unique = true)
  private String email;

  @Column(name = "password_hash", nullable = false)
  private String passwordHash;

  @Column(name = "first_name", nullable = false)
  private String firstName;

  @Column(name = "last_name", nullable = false)
  private String lastName;

  @Column(name = "phone_encrypted")
  private String phoneEncrypted;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false)
  private UserStatus status;

  @Column(name = "mfa_enabled", nullable = false)
  private boolean mfaEnabled;

  @Column(name = "mfa_secret")
  private String mfaSecret;

  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

  @ElementCollection(fetch = FetchType.EAGER)
  @CollectionTable(name = "user_roles", joinColumns = @JoinColumn(name = "user_id"))
  @Column(name = "role", nullable = false)
  @Enumerated(EnumType.STRING)
  private Set<Role> roles = new HashSet<>();

  protected UserAccount() {}

  private UserAccount(
      UUID id,
      String email,
      String passwordHash,
      String firstName,
      String lastName,
      String phoneEncrypted,
      Role role) {
    this.id = id;
    this.email = email;
    this.passwordHash = passwordHash;
    this.firstName = firstName;
    this.lastName = lastName;
    this.phoneEncrypted = phoneEncrypted;
    this.status = UserStatus.ACTIVE;
    this.mfaEnabled = false;
    this.createdAt = Instant.now();
    this.roles.add(role);
  }

  /** Cree un compte actif avec un seul role. */
  public static UserAccount create(
      String email,
      String passwordHash,
      String firstName,
      String lastName,
      String phoneEncrypted,
      Role role) {
    return new UserAccount(
        UUID.randomUUID(), email, passwordHash, firstName, lastName, phoneEncrypted, role);
  }

  public UUID id() {
    return id;
  }

  public String email() {
    return email;
  }

  public String passwordHash() {
    return passwordHash;
  }

  public String firstName() {
    return firstName;
  }

  public String lastName() {
    return lastName;
  }

  public String phoneEncrypted() {
    return phoneEncrypted;
  }

  public UserStatus status() {
    return status;
  }

  public boolean mfaEnabled() {
    return mfaEnabled;
  }

  public String mfaSecret() {
    return mfaSecret;
  }

  public Instant createdAt() {
    return createdAt;
  }

  public Set<Role> roles() {
    return Set.copyOf(roles);
  }

  public void changeStatus(UserStatus newStatus) {
    this.status = newStatus;
  }

  public void enableMfa(String secret) {
    this.mfaSecret = secret;
    this.mfaEnabled = true;
  }

  public void startMfaSetup(String secret) {
    this.mfaSecret = secret;
  }

  @Override
  public boolean equals(Object other) {
    return other instanceof UserAccount account && Objects.equals(id, account.id);
  }

  @Override
  public int hashCode() {
    return Objects.hashCode(id);
  }
}
