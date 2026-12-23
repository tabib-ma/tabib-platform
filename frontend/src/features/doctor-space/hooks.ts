import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import type { DoctorMe, Schedule, ScheduleRequest, UpdateProfileRequest } from '../../shared/api/types';
import { addAbsence, getMyProfile, getMySchedule, removeAbsence, replaceMySchedule, updateMyProfile } from './api';

export function useMyProfile() {
  return useQuery({ queryKey: ['doctor-me'], queryFn: getMyProfile, retry: false });
}

export function useMySchedule() {
  return useQuery({ queryKey: ['doctor-schedule'], queryFn: getMySchedule, retry: false });
}

export function useUpdateProfile() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (input: UpdateProfileRequest) => updateMyProfile(input),
    onSuccess: (profile: DoctorMe) => {
      qc.setQueryData(['doctor-me'], profile);
      void qc.invalidateQueries({ queryKey: ['doctors'] });
    },
  });
}

export function useReplaceSchedule() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (input: ScheduleRequest) => replaceMySchedule(input),
    onSuccess: (schedule: Schedule) => {
      qc.setQueryData(['doctor-schedule'], schedule);
      void qc.invalidateQueries({ queryKey: ['doctor-slots'] });
    },
  });
}

export function useAddAbsence() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: addAbsence,
    onSuccess: () => {
      void qc.invalidateQueries({ queryKey: ['doctor-schedule'] });
      void qc.invalidateQueries({ queryKey: ['doctor-slots'] });
    },
  });
}

export function useRemoveAbsence() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (id: string) => removeAbsence(id),
    onSuccess: () => {
      void qc.invalidateQueries({ queryKey: ['doctor-schedule'] });
      void qc.invalidateQueries({ queryKey: ['doctor-slots'] });
    },
  });
}
