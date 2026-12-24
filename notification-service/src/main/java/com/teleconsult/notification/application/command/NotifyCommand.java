package com.teleconsult.notification.application.command;

import java.time.Instant;
import java.util.UUID;

/** Evenement de rendez-vous a notifier, recu depuis la messagerie. */
public record NotifyCommand(
    String eventType, UUID appointmentId, UUID patientId, UUID doctorId, Instant startAt) {}
