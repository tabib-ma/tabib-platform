import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import type { Role, UserStatus, VerificationStatus } from '../../shared/api/types';
import {
  changeUserStatus,
  createSpecialty,
  deleteSpecialty,
  getStats,
  listDoctors,
  listSpecialties,
  listUsers,
  verifyDoctor,
} from './api';

export function useUsers(params: { role?: Role; status?: UserStatus; page: number }) {
  return useQuery({ queryKey: ['admin-users', params.role ?? 'all', params.status ?? 'all', params.page], queryFn: () => listUsers(params) });
}

export function useChangeUserStatus() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (v: { id: string; status: UserStatus }) => changeUserStatus(v.id, v.status),
    onSuccess: () => qc.invalidateQueries({ queryKey: ['admin-users'] }),
  });
}

export function usePendingDoctors(page: number) {
  return useQuery({ queryKey: ['admin-doctors', page], queryFn: () => listDoctors({ status: 'PENDING_REVIEW', page }) });
}

export function useVerifyDoctor() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (v: { id: string; status: Extract<VerificationStatus, 'VERIFIED' | 'REJECTED'>; comment?: string }) =>
      verifyDoctor(v.id, v.status, v.comment),
    // Même après un échec : un autre administrateur a pu traiter la fiche entre temps.
    onSettled: () => qc.invalidateQueries({ queryKey: ['admin-doctors'] }),
  });
}

export function useAdminSpecialties() {
  return useQuery({ queryKey: ['specialties'], queryFn: listSpecialties });
}

export function useCreateSpecialty() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: createSpecialty,
    onSuccess: () => qc.invalidateQueries({ queryKey: ['specialties'] }),
  });
}

export function useDeleteSpecialty() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (code: string) => deleteSpecialty(code),
    onSuccess: () => qc.invalidateQueries({ queryKey: ['specialties'] }),
  });
}

export function useStats(from: string, to: string) {
  return useQuery({ queryKey: ['admin-stats', from, to], queryFn: () => getStats(from, to) });
}
