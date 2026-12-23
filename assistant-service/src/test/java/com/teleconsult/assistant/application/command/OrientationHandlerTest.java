package com.teleconsult.assistant.application.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.teleconsult.assistant.domain.port.DoctorDirectoryPort;
import com.teleconsult.assistant.domain.port.EmergencyPolicy;
import com.teleconsult.assistant.domain.port.SpecialtyClassifier;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class OrientationHandlerTest {

  private final EmergencyPolicy emergencyPolicy = mock(EmergencyPolicy.class);
  private final SpecialtyClassifier classifier = mock(SpecialtyClassifier.class);
  private final DoctorDirectoryPort doctorDirectory = mock(DoctorDirectoryPort.class);
  private final OrientationHandler handler =
      new OrientationHandler(emergencyPolicy, classifier, doctorDirectory);

  @Test
  void renvoieUneAlerteQuandUrgenceDetectee() {
    when(emergencyPolicy.isEmergency(any())).thenReturn(true);

    OrientationResponse response = handler.orient(new OrientationQuery("douleur thoracique"));

    assertThat(response.emergency()).isTrue();
    assertThat(response.emergencyNumber()).isEqualTo("141");
    assertThat(response.specialty()).isNull();
  }

  @Test
  void proposeLaMedecineGeneraleAvecConfianceBasse() {
    when(emergencyPolicy.isEmergency(any())).thenReturn(false);
    when(classifier.classify(any())).thenReturn("GENERAL_MEDICINE");
    when(doctorDirectory.findVerified(eq("GENERAL_MEDICINE"), anyInt())).thenReturn(List.of());

    OrientationResponse response = handler.orient(new OrientationQuery("fatigue generale"));

    assertThat(response.emergency()).isFalse();
    assertThat(response.confidence()).isEqualTo("LOW");
    assertThat(response.specialty().name()).isEqualTo("Medecine generale");
    assertThat(response.disclaimer()).isEqualTo(OrientationResponse.DISCLAIMER);
  }

  @Test
  void proposeUneSpecialiteEtSesMedecinsVerifies() {
    when(emergencyPolicy.isEmergency(any())).thenReturn(false);
    when(classifier.classify(any())).thenReturn("CARDIOLOGY");
    when(doctorDirectory.findVerified(eq("CARDIOLOGY"), anyInt()))
        .thenReturn(List.of(new Object()));

    OrientationResponse response = handler.orient(new OrientationQuery("palpitations"));

    assertThat(response.confidence()).isEqualTo("MEDIUM");
    assertThat(response.specialty().code()).isEqualTo("CARDIOLOGY");
    assertThat(response.specialty().name()).isEqualTo("Cardiologie");
    assertThat(response.doctors()).hasSize(1);
  }

  @Test
  void couvreTousLesLibellesDeSpecialite() {
    when(emergencyPolicy.isEmergency(any())).thenReturn(false);
    when(doctorDirectory.findVerified(any(), anyInt())).thenReturn(List.of());
    Map<String, String> expected =
        Map.of(
            "DERMATOLOGY", "Dermatologie",
            "PEDIATRICS", "Pediatrie",
            "PSYCHIATRY", "Psychiatrie",
            "GYNECOLOGY", "Gynecologie");

    expected.forEach((code, name) -> {
      when(classifier.classify(any())).thenReturn(code);
      OrientationResponse response = handler.orient(new OrientationQuery("symptome"));
      assertThat(response.specialty().name()).isEqualTo(name);
    });
  }
}
