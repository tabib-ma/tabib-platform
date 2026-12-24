package com.teleconsult.doctor.profile.web;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.teleconsult.doctor.profile.model.VerificationStatus;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Corps de PATCH /api/admin/doctors/{id}/verification : VERIFIED ou REJECTED. Contrat :
 * contracts/http/doctor/verification-request.schema.json.
 */
public record VerificationRequest(
    @NotNull VerificationStatus status, @Size(max = 300) String comment) {

  @JsonIgnore
  @AssertTrue(message = "Le commentaire est obligatoire en cas de refus.")
  public boolean isCommentPresentWhenRejected() {
    return status != VerificationStatus.REJECTED || (comment != null && !comment.isBlank());
  }
}
