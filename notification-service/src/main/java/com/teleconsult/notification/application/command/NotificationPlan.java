package com.teleconsult.notification.application.command;

import com.teleconsult.notification.domain.event.RecipientRole;
import com.teleconsult.notification.domain.model.TemplateName;
import java.util.Set;

/** Une ligne de contracts/notification/event-mapping.json. */
public record NotificationPlan(
    String eventType, TemplateName template, Set<RecipientRole> recipients) {}
