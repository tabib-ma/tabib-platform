package com.teleconsult.appointment.application.query;

import com.teleconsult.appointment.domain.exception.AppointmentErrorCode;
import com.teleconsult.appointment.domain.exception.AppointmentException;
import com.teleconsult.appointment.domain.model.AppointmentSnapshot;
import com.teleconsult.appointment.domain.model.AppointmentStatus;
import com.teleconsult.appointment.domain.port.AppointmentRepository;
import com.teleconsult.appointment.domain.port.DoctorDirectoryPort;
import com.teleconsult.appointment.domain.port.ReadAuditPort;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Lectures des rendez-vous : liste du patient, detail, creneaux pris d'un medecin. */
@Service
public class AppointmentQueryService {

  private static final int DEFAULT_SIZE = 20;
  private static final int MAX_SIZE = 100;

  private final AppointmentRepository repository;
  private final DoctorDirectoryPort doctors;
  private final ReadAuditPort audit;

  public AppointmentQueryService(
      AppointmentRepository repository, DoctorDirectoryPort doctors, ReadAuditPort audit) {
    this.repository = repository;
    this.doctors = doctors;
    this.audit = audit;
  }

  @Transactional(readOnly = true)
  public AppointmentPageResponse myAppointments(
      UUID userId, AppointmentStatus status, int page, int size) {
    int safePage = Math.max(page, 0);
    int safeSize = clamp(size);
    List<AppointmentSnapshot> snapshots =
        repository.findSnapshotsForUser(userId, status, safePage, safeSize);
    Map<UUID, String> names = new HashMap<>();
    List<AppointmentViewResponse> content =
        snapshots.stream()
            .map(snapshot ->
                AppointmentViewResponse.from(snapshot, resolveName(names, snapshot.doctorId())))
            .toList();
    long total = repository.countForUser(userId, status);
    audit.recordListRead(userId);
    return new AppointmentPageResponse(content, safePage, safeSize, total);
  }

  @Transactional(readOnly = true)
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
        snapshot, doctors.displayName(snapshot.doctorId()).orElse(null));
  }

  /** Resout le nom une seule fois par medecin, pour eviter les appels repetes dans une liste. */
  private String resolveName(Map<UUID, String> cache, UUID doctorId) {
    return cache.computeIfAbsent(doctorId, id -> doctors.displayName(id).orElse(null));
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
