package com.teleconsult.doctor.specialty.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.Objects;

/** Specialite medicale du referentiel (code stable, nom affichable). */
@Entity
@Table(name = "specialties")
public class Specialty {

  @Id private String code;

  @Column(nullable = false, unique = true)
  private String name;

  @Column(nullable = false)
  private boolean active;

  protected Specialty() {}

  public Specialty(String code, String name, boolean active) {
    this.code = code;
    this.name = name;
    this.active = active;
  }

  public String code() {
    return code;
  }

  public String name() {
    return name;
  }

  public boolean active() {
    return active;
  }

  public void rename(String newName) {
    this.name = newName;
  }

  public void setActive(boolean newActive) {
    this.active = newActive;
  }

  @Override
  public boolean equals(Object other) {
    return other instanceof Specialty specialty && Objects.equals(code, specialty.code);
  }

  @Override
  public int hashCode() {
    return Objects.hashCode(code);
  }
}
