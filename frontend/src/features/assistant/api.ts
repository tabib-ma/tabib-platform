import { apiFetch } from '../../shared/api';
import type { OrientationResponse } from '../../shared/api/types';

export function orient(question: string): Promise<OrientationResponse> {
  return apiFetch<OrientationResponse>('/assistant/orientation', { method: 'POST', body: { question } });
}
