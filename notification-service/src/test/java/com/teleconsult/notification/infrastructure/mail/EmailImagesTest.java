package com.teleconsult.notification.infrastructure.mail;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.teleconsult.notification.application.command.EmailSettings;
import com.teleconsult.notification.domain.event.AppointmentEventView;
import com.teleconsult.notification.domain.model.EmailContext;
import com.teleconsult.notification.domain.model.Recipient;
import com.teleconsult.notification.domain.model.RenderedEmail;
import com.teleconsult.notification.domain.model.TemplateName;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeBodyPart;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeMultipart;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;
import javax.imageio.ImageIO;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.mail.javamail.JavaMailSender;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;

/** Images des emails. Contrat : contracts/notification/email-context.schema.json. */
class EmailImagesTest {

  private static final Pattern SOURCE = Pattern.compile("src=\"([^\"]+)\"");

  /** Un nom saisi ne doit ni citer ni joindre une image. */
  private static final Recipient TO =
      new Recipient(UUID.randomUUID(), "<img src=\"cid:autre\">", "patient@example.ma", true);

  private final ThymeleafTemplateRenderer renderer = new ThymeleafTemplateRenderer(engine());
  private final JavaMailSender mail = mock();
  private final SmtpNotificationSender sender =
      new SmtpNotificationSender(
          mail,
          new EmailSettings("https://tabib.ma", "Africa/Casablanca", "x@tabib.ma", Duration.ZERO));

  @ParameterizedTest
  @EnumSource(TemplateName.class)
  void jointChaqueImageCiteeEtAucuneAutre(TemplateName template) throws Exception {
    var message = new MimeMessage((Session) null);
    when(mail.createMimeMessage()).thenReturn(message);
    RenderedEmail email = render(template);

    sender.send(TO, email.subject(), email.html());

    verify(mail).send(message);
    List<String> cited =
        SOURCE.matcher(email.html()).results().map(source -> source.group(1)).toList();
    assertThat(cited).contains("cid:logo").allMatch(source -> source.startsWith("cid:"));
    assertThat(attached(message)).containsExactlyInAnyOrderElementsOf(cited);
  }

  /** Beaucoup de messageries bloquent les images tant que le lecteur ne les demande pas. */
  @ParameterizedTest
  @EnumSource(TemplateName.class)
  void resteComprehensibleSansLesImages(TemplateName template) {
    RenderedEmail email = render(template);
    String heading = email.subject().replace('-', '\u2011') + "</h1>";

    assertThat(email.html())
        .contains("<title>" + email.subject() + "</title>", heading, "alt=\"tabib\"");
  }

  private RenderedEmail render(TemplateName template) {
    if (template == TemplateName.WELCOME) {
      return renderer.render(EmailContext.welcome(TO, "https://tabib.ma"));
    }
    UUID id = UUID.randomUUID();
    var event =
        new AppointmentEventView(
            id, "X", id, id, id, Instant.parse("2026-07-15T09:30:00Z"), "CONFIRMED");
    return renderer.render(
        EmailContext.appointment(
            template, TO, event, "Amina Idrissi", "Africa/Casablanca", "https://tabib.ma"));
  }

  private static List<String> attached(MimeMessage message) throws Exception {
    assertThat(message.getContent()).isInstanceOf(MimeMultipart.class);
    var parts = (MimeMultipart) message.getContent();
    List<String> sources = new ArrayList<>();
    for (int i = 1; i < parts.getCount(); i++) {
      var part = (MimeBodyPart) parts.getBodyPart(i);
      assertThat(ImageIO.read(part.getInputStream())).isNotNull();
      sources.add("cid:" + part.getContentID().replaceAll("[<>]", ""));
    }
    return sources;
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
