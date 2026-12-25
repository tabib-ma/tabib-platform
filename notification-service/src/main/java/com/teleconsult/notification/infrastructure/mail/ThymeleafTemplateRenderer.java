package com.teleconsult.notification.infrastructure.mail;

import com.teleconsult.notification.domain.model.EmailContext;
import com.teleconsult.notification.domain.model.RenderedEmail;
import com.teleconsult.notification.domain.model.TemplateName;
import com.teleconsult.notification.domain.port.TemplateRenderer;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import org.springframework.stereotype.Component;
import org.thymeleaf.ITemplateEngine;
import org.thymeleaf.context.Context;

/** Un fichier templates/{nom}.html par modèle. Voir email-context.schema.json. */
@Component
class ThymeleafTemplateRenderer implements TemplateRenderer {

  private static final DateTimeFormatter DATE =
      DateTimeFormatter.ofPattern("EEEE d MMMM yyyy 'à' HH:mm", Locale.FRENCH);

  private final ITemplateEngine engine;

  ThymeleafTemplateRenderer(ITemplateEngine engine) {
    this.engine = engine;
  }

  @Override
  public RenderedEmail render(EmailContext email) {
    String subject = subject(email.template());
    var variables = new Context(Locale.FRENCH);
    variables.setVariable("title", subject);
    variables.setVariable("name", email.recipient().displayName());
    variables.setVariable("url", email.appUrl());
    if (email instanceof EmailContext.AppointmentContext context) {
      EmailContext.AppointmentInfo appointment = context.appointment();
      variables.setVariable("doctor", appointment.doctorName());
      variables.setVariable(
          "date", DATE.format(appointment.startAt().atZone(ZoneId.of(appointment.timezone()))));
    }
    return new RenderedEmail(subject, engine.process(email.template().toString(), variables));
  }

  private static String subject(TemplateName template) {
    return switch (template) {
      case WELCOME -> "Bienvenue sur Tabib";
      case APPOINTMENT_REQUESTED -> "Demande de rendez-vous enregistrée";
      case APPOINTMENT_CONFIRMED -> "Rendez-vous confirmé";
      case APPOINTMENT_REJECTED -> "Demande de rendez-vous refusée";
      case APPOINTMENT_CANCELLED -> "Rendez-vous annulé";
      case APPOINTMENT_REMINDER -> "Rappel de votre rendez-vous";
    };
  }
}
