import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { ApiError } from '../../shared/api';
import type { AppointmentStatus } from '../../shared/api/types';
import {
  book,
  cancelAppointment,
  confirmAppointment,
  endConsultation,
  getAppointment,
  joinConsultation,
  myAppointments,
  rejectAppointment,
  startConsultation,
  type BookInput,
} from './api';

/** React Query suspend ces rafraîchissements quand l'onglet est caché. */
const REFRESH_MS = 15_000;
/** Statuts depuis lesquels la salle peut encore s'ouvrir. */
const WAITING = new Set<AppointmentStatus | undefined>(['PENDING', 'CONFIRMED']);

export function useMyAppointments(status?: AppointmentStatus) {
  return useQuery({
    queryKey: ['appointments', 'mine', status ?? 'all'],
    queryFn: () => myAppointments({ status }),
    refetchInterval: REFRESH_MS,
  });
}

export function useAppointment(id: string) {
  return useQuery({
    queryKey: ['appointment', id],
    queryFn: () => getAppointment(id),
    enabled: Boolean(id),
    refetchInterval: (query) => (WAITING.has(query.state.data?.status) ? REFRESH_MS : false),
  });
}

export function useConsultationJoin(id: string, enabled: boolean) {
  return useQuery({
    queryKey: ['consultation', id],
    queryFn: () => joinConsultation(id),
    enabled: Boolean(id) && enabled,
    retry: false,
    refetchInterval: (query) => (query.state.data ? false : REFRESH_MS),
  });
}

export function useBookAppointment() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (input: BookInput) => book(input),
    onSuccess: () => {
      void qc.invalidateQueries({ queryKey: ['appointments'] });
      void qc.invalidateQueries({ queryKey: ['doctor-slots'] });
    },
    onError: (error) => {
      if (error instanceof ApiError && error.code === 'APPT_SLOT_TAKEN') void qc.invalidateQueries({ queryKey: ['doctor-slots'] });
    },
  });
}

/** Mutations de cycle de vie ; chacune rafraîchit les listes concernées. */
export function useAppointmentActions() {
  const qc = useQueryClient();
  const invalidate = () => {
    void qc.invalidateQueries({ queryKey: ['appointments'] });
    void qc.invalidateQueries({ queryKey: ['appointment'] });
  };
  return {
    cancel: useMutation({ mutationFn: (v: { id: string; reason?: string }) => cancelAppointment(v.id, v.reason), onSuccess: invalidate }),
    confirm: useMutation({ mutationFn: (id: string) => confirmAppointment(id), onSuccess: invalidate }),
    reject: useMutation({ mutationFn: (v: { id: string; reason: string }) => rejectAppointment(v.id, v.reason), onSuccess: invalidate }),
    start: useMutation({ mutationFn: (id: string) => startConsultation(id), onSuccess: invalidate }),
    end: useMutation({ mutationFn: (id: string) => endConsultation(id), onSuccess: invalidate }),
  };
}
