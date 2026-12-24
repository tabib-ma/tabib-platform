import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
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

export function useMyAppointments(status?: AppointmentStatus) {
  return useQuery({ queryKey: ['appointments', 'mine', status ?? 'all'], queryFn: () => myAppointments({ status }) });
}

export function useAppointment(id: string) {
  return useQuery({ queryKey: ['appointment', id], queryFn: () => getAppointment(id), enabled: Boolean(id) });
}

export function useConsultationJoin(id: string, enabled: boolean) {
  return useQuery({ queryKey: ['consultation', id], queryFn: () => joinConsultation(id), enabled: Boolean(id) && enabled, retry: false });
}

export function useBookAppointment() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (input: BookInput) => book(input),
    onSuccess: () => {
      void qc.invalidateQueries({ queryKey: ['appointments'] });
      void qc.invalidateQueries({ queryKey: ['doctor-slots'] });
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
