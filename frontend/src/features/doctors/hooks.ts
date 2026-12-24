import { useQuery } from '@tanstack/react-query';
import type { SlotTime } from '../../shared/api/types';
import { getAvailableSlots, getBookedSlots, getDoctor, listDoctors, listSpecialties } from './api';

export function useSpecialties() {
  return useQuery({ queryKey: ['specialties'], queryFn: listSpecialties, staleTime: 3_600_000 });
}

export function useDoctors(params: { specialty?: string } = {}) {
  return useQuery({ queryKey: ['doctors', params.specialty ?? 'all'], queryFn: () => listDoctors({ specialty: params.specialty }) });
}

export function useDoctor(id: string) {
  return useQuery({ queryKey: ['doctor', id], queryFn: () => getDoctor(id), enabled: Boolean(id) });
}

/** Créneaux libres = créneaux théoriques moins créneaux déjà pris, sur quatorze jours. */
export function useFreeSlots(id: string, fromIso: string, toIso: string) {
  return useQuery({
    queryKey: ['doctor-slots', id, fromIso, toIso],
    enabled: Boolean(id),
    queryFn: async (): Promise<SlotTime[]> => {
      const [available, booked] = await Promise.all([
        getAvailableSlots(id, fromIso, toIso),
        getBookedSlots(id, fromIso, toIso),
      ]);
      const taken = new Set(booked.slots.map((s) => s.startAt));
      return available.slots.filter((s) => !taken.has(s.startAt));
    },
  });
}
