package com.teleconsult.notification.domain.model;

import com.teleconsult.notification.domain.event.AppointmentEventView;
import java.time.Instant;
import java.util.UUID;

/**
 * Variables d'un modèle d'email, sans motif. Un type par branche du schéma : la bienvenue n'a
 * jamais de rendez-vous, les autres en ont toujours un. Contrat :
 * contracts/notification/email-context.schema.json.
 */
public sealed interface EmailContext {

  TemplateName template();

  Contact recipient();

  String appUrl();

  static EmailContext welcome(Recipient to, String appUrl) {
    return new WelcomeContext(TemplateName.WELCOME, "fr", Contact.of(to), appUrl);
  }

  static EmailContext appointment(
      TemplateName template,
      Recipient to,
      AppointmentEventView event,
      String doctorName,
      String timezone,
      String appUrl) {
    return new AppointmentContext(
        template,
        "fr",
        Contact.of(to),
        new AppointmentInfo(
            event.appointmentId(), event.startAt(), timezone, doctorName, event.status()),
        appUrl + "/rendez-vous/" + event.appointmentId());
  }

  record WelcomeContext(TemplateName template, String locale, Contact recipient, String appUrl)
      implements EmailContext {}

  record AppointmentContext(
      TemplateName template,
      String locale,
      Contact recipient,
      AppointmentInfo appointment,
      String appUrl)
      implements EmailContext {}

  record Contact(String displayName, String email) {
    static Contact of(Recipient to) {
      return new Contact(to.displayName(), to.email());
    }
  }

  record AppointmentInfo(
      UUID appointmentId, Instant startAt, String timezone, String doctorName, String status) {}
}
