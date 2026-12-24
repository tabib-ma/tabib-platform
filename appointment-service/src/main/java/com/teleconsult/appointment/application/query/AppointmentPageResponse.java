package com.teleconsult.appointment.application.query;

import java.util.List;

/** Page de rendez-vous renvoyee par la liste (GET /api/appointments/me). */
public record AppointmentPageResponse(
    List<AppointmentViewResponse> content, int page, int size, long totalElements) {}
