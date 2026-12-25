import { apiFetch } from '../../shared/api';
import type {
  AppointmentStats,
  DoctorMe,
  DoctorVerificationPage,
  Role,
  Specialty,
  SpecialtyRequest,
  UserPage,
  UserProfile,
  UserStatus,
  VerificationStatus,
} from '../../shared/api/types';

export function listUsers(params: { role?: Role; status?: UserStatus; page?: number; size?: number } = {}): Promise<UserPage> {
  return apiFetch<UserPage>('/admin/users', {
    query: { role: params.role, status: params.status, page: params.page ?? 0, size: params.size ?? 20 },
  });
}

export function changeUserStatus(id: string, status: UserStatus): Promise<UserProfile> {
  return apiFetch<UserProfile>(`/admin/users/${id}/status`, { method: 'PATCH', body: { status } });
}

export function listDoctors(params: { status: VerificationStatus; page: number }): Promise<DoctorVerificationPage> {
  return apiFetch<DoctorVerificationPage>('/admin/doctors', { query: { status: params.status, page: params.page, size: 20 } });
}

export function verifyDoctor(id: string, status: Extract<VerificationStatus, 'VERIFIED' | 'REJECTED'>, comment?: string): Promise<DoctorMe> {
  return apiFetch<DoctorMe>(`/admin/doctors/${id}/verification`, { method: 'PATCH', body: comment ? { status, comment } : { status } });
}

export function listSpecialties(): Promise<Specialty[]> {
  return apiFetch<Specialty[]>('/specialties');
}

export function createSpecialty(input: SpecialtyRequest): Promise<Specialty> {
  return apiFetch<Specialty>('/admin/specialties', { method: 'POST', body: input });
}

export async function deleteSpecialty(code: string): Promise<void> {
  await apiFetch<unknown>(`/admin/specialties/${code}`, { method: 'DELETE' });
}

export function getStats(from: string, to: string): Promise<AppointmentStats> {
  return apiFetch<AppointmentStats>('/admin/appointments/stats', { query: { from, to } });
}
