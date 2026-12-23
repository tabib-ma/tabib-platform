import { apiFetch } from '../../shared/api';
import type { AppointmentDetail, AppointmentPage, AppointmentStatus, ConsultationJoin } from '../../shared/api/types';

export interface BookInput {
  doctorId: string;
  startAt: string;
  reason?: string;
  idempotencyKey: string;
}

export function book(input: BookInput): Promise<AppointmentDetail> {
  return apiFetch<AppointmentDetail>('/appointments', {
    method: 'POST',
    body: { doctorId: input.doctorId, startAt: input.startAt, reason: input.reason },
    idempotencyKey: input.idempotencyKey,
  });
}

export function myAppointments(params: { status?: AppointmentStatus; page?: number; size?: number } = {}): Promise<AppointmentPage> {
  return apiFetch<AppointmentPage>('/appointments/me', {
    query: { status: params.status, page: params.page ?? 0, size: params.size ?? 50 },
  });
}

export function getAppointment(id: string): Promise<AppointmentDetail> {
  return apiFetch<AppointmentDetail>(`/appointments/${id}`);
}

export function cancelAppointment(id: string, reason?: string): Promise<AppointmentDetail> {
  return apiFetch<AppointmentDetail>(`/appointments/${id}/cancel`, { method: 'PATCH', body: reason ? { reason } : {} });
}

export function confirmAppointment(id: string): Promise<AppointmentDetail> {
  return apiFetch<AppointmentDetail>(`/appointments/${id}/confirm`, { method: 'PATCH' });
}

export function rejectAppointment(id: string, reason: string): Promise<AppointmentDetail> {
  return apiFetch<AppointmentDetail>(`/appointments/${id}/reject`, { method: 'PATCH', body: { reason } });
}

export function startConsultation(id: string): Promise<ConsultationJoin> {
  return apiFetch<ConsultationJoin>(`/appointments/${id}/consultation/start`, { method: 'POST' });
}

export function joinConsultation(id: string): Promise<ConsultationJoin> {
  return apiFetch<ConsultationJoin>(`/appointments/${id}/consultation/join`);
}

export function endConsultation(id: string): Promise<AppointmentDetail> {
  return apiFetch<AppointmentDetail>(`/appointments/${id}/consultation/end`, { method: 'POST' });
}
