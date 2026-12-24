package com.teleconsult.notification.domain.port;

import com.teleconsult.notification.domain.model.EmailContext;
import com.teleconsult.notification.domain.model.RenderedEmail;

/** Met en forme un email. Contrat : contracts/notification/email-context.schema.json. */
public interface TemplateRenderer {

  RenderedEmail render(EmailContext context);
}
