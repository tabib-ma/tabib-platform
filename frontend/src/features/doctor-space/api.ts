import { apiFetch } from '../../shared/api';
import type {
  Absence,
  AbsenceRequest,
  DoctorMe,
  Schedule,
  ScheduleRequest,
  UpdateProfileRequest,
} from '../../shared/api/types';

export function getMyProfile(): Promise<DoctorMe> {
  return apiFetch<DoctorMe>('/doctors/me');
}

export function updateMyProfile(input: UpdateProfileRequest): Promise<DoctorMe> {
  return apiFetch<DoctorMe>('/doctors/me', { method: 'PUT', body: input });
}

export function getMySchedule(): Promise<Schedule> {
  return apiFetch<Schedule>('/doctors/me/schedule');
}

export function replaceMySchedule(input: ScheduleRequest): Promise<Schedule> {
  return apiFetch<Schedule>('/doctors/me/schedule', { method: 'PUT', body: input });
}

export function addAbsence(input: AbsenceRequest): Promise<Absence> {
  return apiFetch<Absence>('/doctors/me/absences', { method: 'POST', body: input });
}

export async function removeAbsence(id: string): Promise<void> {
  await apiFetch<unknown>(`/doctors/me/absences/${id}`, { method: 'DELETE' });
}
