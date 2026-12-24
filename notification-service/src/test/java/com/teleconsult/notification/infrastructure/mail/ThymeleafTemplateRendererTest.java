package com.teleconsult.notification.infrastructure.mail;

import static org.assertj.core.api.Assertions.assertThat;

import com.teleconsult.notification.domain.event.AppointmentEventView;
import com.teleconsult.notification.domain.model.EmailContext;
import com.teleconsult.notification.domain.model.Recipient;
import com.teleconsult.notification.domain.model.RenderedEmail;
import com.teleconsult.notification.domain.model.TemplateName;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;

/** Contrat : contracts/notification/email-context.schema.json. */
class ThymeleafTemplateRendererTest {

  private static final Recipient TO =
      new Recipient(UUID.randomUUID(), "<b>Youssef</b>", "patient@example.ma", true);

  private final ThymeleafTemplateRenderer renderer = new ThymeleafTemplateRenderer(engine());

  @ParameterizedTest
  @EnumSource(value = TemplateName.class, mode = EnumSource.Mode.EXCLUDE, names = "WELCOME")
  void ecritLeRendezVousEnFrancaisALHeureDuMaroc(TemplateName template) {
    UUID id = UUID.randomUUID();
    // Été 2026 : UTC+1 dans toutes les versions de tzdata (GMT permanent depuis septembre 2026).
    var event =
        new AppointmentEventView(
            id, "X", id, id, id, Instant.parse("2026-07-15T09:30:00Z"), "CONFIRMED");

    RenderedEmail email =
        renderer.render(
            EmailContext.appointment(
                template, TO, event, "Amina Idrissi", "Africa/Casablanca", "https://tabib.ma"));

    assertThat(email.subject()).containsIgnoringCase("rendez-vous");
    assertThat(email.html())
        .contains("lang=\"fr\"", "&lt;b&gt;Youssef", "Amina Idrissi")
        .contains("mercredi 15 juillet 2026 à 10:30", "https://tabib.ma/rendez-vous/" + id)
        .doesNotContain("<b>Youssef", " th:");
  }

  @Test
  void souhaiteLaBienvenueSansRendezVous() {
    RenderedEmail email = renderer.render(EmailContext.welcome(TO, "https://tabib.ma"));

    assertThat(email.subject()).isEqualTo("Bienvenue sur Tabib");
    assertThat(email.html()).contains("Bienvenue", "https://tabib.ma").doesNotContain("Médecin");
  }

  private static SpringTemplateEngine engine() {
    var files = new ClassLoaderTemplateResolver();
    files.setPrefix("templates/");
    files.setSuffix(".html");
    files.setCharacterEncoding("UTF-8");
    var engine = new SpringTemplateEngine();
    engine.setTemplateResolver(files);
    return engine;
  }
}
