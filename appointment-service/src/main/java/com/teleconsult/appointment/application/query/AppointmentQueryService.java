package com.teleconsult.appointment.application.query;

import com.teleconsult.appointment.domain.exception.AppointmentErrorCode;
import com.teleconsult.appointment.domain.exception.AppointmentException;
import com.teleconsult.appointment.domain.model.AppointmentSnapshot;
import com.teleconsult.appointment.domain.model.AppointmentStatus;
import com.teleconsult.appointment.domain.port.AppointmentRepository;
import com.teleconsult.appointment.domain.port.DoctorDirectoryPort;
import com.teleconsult.appointment.domain.port.ReadAuditPort;
import com.teleconsult.platform.errors.TechnicalException;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Lectures des rendez-vous : liste du patient, detail, creneaux pris d'un medecin. */
@Service
public class AppointmentQueryService {

  private static final Logger LOG = LoggerFactory.getLogger(AppointmentQueryService.class);
  private static final int DEFAULT_SIZE = 20;
  private static final int MAX_SIZE = 100;

  /** Un échec isolé ne concerne qu'un médecin ; deux de suite, doctor-service lui-même. */
  private static final int MAX_FAILURES_IN_A_ROW = 2;

  private final AppointmentRepository repository;
  private final DoctorDirectoryPort doctors;
  private final ReadAuditPort audit;

  public AppointmentQueryService(
      AppointmentRepository repository, DoctorDirectoryPort doctors, ReadAuditPort audit) {
    this.repository = repository;
    this.doctors = doctors;
    this.audit = audit;
  }

  /** Sans transaction : l'attente de doctor-service ne retient aucune connexion à la base. */
  public AppointmentPageResponse myAppointments(
      UUID userId, AppointmentStatus status, int page, int size) {
    int safePage = Math.max(page, 0);
    int safeSize = clamp(size);
    List<AppointmentSnapshot> snapshots =
        repository.findSnapshotsForUser(userId, status, safePage, safeSize);
    long total = repository.countForUser(userId, status);
    Map<UUID, String> names = doctorNames(snapshots);
    List<AppointmentViewResponse> content =
        snapshots.stream()
            .map(snapshot -> AppointmentViewResponse.from(snapshot, names.get(snapshot.doctorId())))
            .toList();
    audit.recordListRead(userId);
    return new AppointmentPageResponse(content, safePage, safeSize, total);
  }

  /** Sans transaction, pour la même raison que la liste. */
  public AppointmentDetailResponse detail(UUID userId, boolean admin, UUID appointmentId) {
    AppointmentSnapshot snapshot =
        repository.findSnapshot(appointmentId).orElseThrow(AppointmentQueryService::notFound);
    boolean participant = userId.equals(snapshot.patientId()) || userId.equals(snapshot.doctorId());
    if (!admin && !participant) {
      throw new AppointmentException(
          AppointmentErrorCode.FORBIDDEN, "Acces interdit a ce rendez-vous.");
    }
    audit.recordDetailRead(userId, appointmentId, admin);
    return AppointmentDetailResponse.from(
        snapshot, doctorNames(List.of(snapshot)).get(snapshot.doctorId()));
  }

  /**
   * Noms connus, par médecin : chaque médecin n'est demandé qu'une fois, même inconnu. Un échec
   * isolé ne vide que son nom ; plusieurs de suite arrêtent la recherche, la liste s'affiche.
   */
  private Map<UUID, String> doctorNames(List<AppointmentSnapshot> snapshots) {
    List<UUID> doctorIds =
        snapshots.stream().map(AppointmentSnapshot::doctorId).distinct().toList();
    Map<UUID, String> names = new HashMap<>();
    int failuresInARow = 0;
    for (UUID doctorId : doctorIds) {
      try {
        doctors.displayName(doctorId).ifPresent(name -> names.put(doctorId, name));
        failuresInARow = 0;
      } catch (TechnicalException failure) {
        LOG.warn("Nom de médecin non affiché : {}", failure.getMessage());
        failuresInARow++;
        if (failuresInARow == MAX_FAILURES_IN_A_ROW) {
          break;
        }
      }
    }
    return names;
  }

  @Transactional(readOnly = true)
  public BookedSlotsResponse bookedSlots(UUID doctorId, Instant from, Instant to) {
    List<BookedSlotsResponse.Slot> slots =
        repository.findActiveByDoctorBetween(doctorId, from, to).stream()
            .map(snapshot -> new BookedSlotsResponse.Slot(snapshot.startAt(), snapshot.endAt()))
            .toList();
    return new BookedSlotsResponse(doctorId, slots);
  }

  private static int clamp(int size) {
    return size < 1 ? DEFAULT_SIZE : Math.min(size, MAX_SIZE);
  }

  private static AppointmentException notFound() {
    return new AppointmentException(AppointmentErrorCode.NOT_FOUND, "Rendez-vous introuvable.");
  }
}
