import { apiFetch } from '../../shared/api';
import type { AvailableSlots, BookedSlots, DoctorPage, DoctorProfile, Specialty } from '../../shared/api/types';

export function listDoctors(params: { specialty?: string; page?: number; size?: number } = {}): Promise<DoctorPage> {
  return apiFetch<DoctorPage>('/doctors', {
    query: { specialty: params.specialty, page: params.page ?? 0, size: params.size ?? 24 },
  });
}

export function getDoctor(id: string): Promise<DoctorProfile> {
  return apiFetch<DoctorProfile>(`/doctors/${id}`);
}

export function getAvailableSlots(id: string, from: string, to: string): Promise<AvailableSlots> {
  return apiFetch<AvailableSlots>(`/doctors/${id}/slots`, { query: { from, to } });
}

export function getBookedSlots(id: string, from: string, to: string): Promise<BookedSlots> {
  return apiFetch<BookedSlots>(`/doctors/${id}/booked-slots`, { query: { from, to } });
}

export function listSpecialties(): Promise<Specialty[]> {
  return apiFetch<Specialty[]>('/specialties');
}
