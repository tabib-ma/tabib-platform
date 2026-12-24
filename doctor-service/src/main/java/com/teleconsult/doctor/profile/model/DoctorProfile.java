package com.teleconsult.doctor.profile.model;

import com.teleconsult.doctor.specialty.model.Specialty;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/** Fiche medecin persistee (table doctor_profiles). L'identifiant est celui du compte DOCTOR. */
@Entity
@Table(name = "doctor_profiles")
public class DoctorProfile {

  @Id private UUID id;

  @Column(name = "display_name", nullable = false)
  private String displayName;

  @Column private String bio;

  @Column(name = "license_number", nullable = false)
  private String licenseNumber;

  @Enumerated(EnumType.STRING)
  @Column(name = "consultation_mode", nullable = false)
  private ConsultationMode consultationMode;

  @Column(name = "slot_duration_minutes", nullable = false)
  private int slotDurationMinutes;

  @Column(nullable = false)
  private String timezone;

  @Enumerated(EnumType.STRING)
  @Column(name = "verification_status", nullable = false)
  private VerificationStatus verificationStatus;

  @Version private long version;

  @ManyToMany(fetch = FetchType.EAGER)
  @JoinTable(
      name = "doctor_specialties",
      joinColumns = @JoinColumn(name = "doctor_id"),
      inverseJoinColumns = @JoinColumn(name = "specialty_code"))
  private Set<Specialty> specialties = new HashSet<>();

  protected DoctorProfile() {}

  /** Cree une fiche en attente de validation a partir d'un compte DOCTOR. */
  public static DoctorProfile pending(UUID userId, String displayName) {
    DoctorProfile profile = new DoctorProfile();
    profile.id = Objects.requireNonNull(userId, "userId");
    String safeName = Objects.requireNonNull(displayName, "displayName");
    profile.displayName = safeName.length() > 120 ? safeName.substring(0, 120) : safeName;
    profile.licenseNumber = "A-COMPLETER";
    profile.consultationMode = ConsultationMode.VIDEO;
    profile.slotDurationMinutes = 30;
    profile.timezone = "Africa/Casablanca";
    profile.verificationStatus = VerificationStatus.PENDING_REVIEW;
    return profile;
  }

  public UUID id() {
    return id;
  }

  public String displayName() {
    return displayName;
  }

  public String bio() {
    return bio;
  }

  public String licenseNumber() {
    return licenseNumber;
  }

  public ConsultationMode consultationMode() {
    return consultationMode;
  }

  public int slotDurationMinutes() {
    return slotDurationMinutes;
  }

  public String timezone() {
    return timezone;
  }

  public VerificationStatus verificationStatus() {
    return verificationStatus;
  }

  /** L'administration fixe le statut de verification du medecin. */
  public void applyVerification(VerificationStatus newStatus) {
    this.verificationStatus = newStatus;
  }

  /** Le medecin fixe son fuseau horaire et la duree de ses creneaux. */
  public void updateSchedule(String newTimezone, int newSlotDurationMinutes) {
    this.timezone = newTimezone;
    this.slotDurationMinutes = newSlotDurationMinutes;
  }

  /** Le medecin met a jour sa fiche ; un profil REJECTED repasse en revue. */
  public void updateProfile(
      String newDisplayName,
      String newBio,
      String newLicenseNumber,
      ConsultationMode newConsultationMode,
      int newSlotDurationMinutes,
      Set<Specialty> newSpecialties) {
    this.displayName = newDisplayName;
    this.bio = newBio;
    this.licenseNumber = newLicenseNumber;
    this.consultationMode = newConsultationMode;
    this.slotDurationMinutes = newSlotDurationMinutes;
    this.specialties.clear();
    this.specialties.addAll(newSpecialties);
    if (this.verificationStatus == VerificationStatus.REJECTED) {
      this.verificationStatus = VerificationStatus.PENDING_REVIEW;
    }
  }

  public long version() {
    return version;
  }

  public Set<Specialty> specialties() {
    return Set.copyOf(specialties);
  }

  @Override
  public boolean equals(Object other) {
    return other instanceof DoctorProfile profile && Objects.equals(id, profile.id);
  }

  @Override
  public int hashCode() {
    return Objects.hashCode(id);
  }
}
