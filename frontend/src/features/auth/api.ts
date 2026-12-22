import { apiFetch, tokenStore } from '../../shared/api';
import { uuid } from '../../shared/lib';
import type {
  LoginResponse,
  MfaConfirmResponse,
  MfaSetupResponse,
  RegisterRequest,
  TokenResponse,
  UserProfile,
} from '../../shared/api/types';

export interface LoginInput {
  email: string;
  password: string; // gitleaks:allow (champ du contrat, pas un secret)
}

export function login(input: LoginInput): Promise<LoginResponse> {
  return apiFetch<LoginResponse>('/auth/login', { method: 'POST', body: input });
}

export function verifyMfa(mfaToken: string, code: string): Promise<TokenResponse> {
  return apiFetch<TokenResponse>('/auth/mfa/verify', { method: 'POST', body: { mfaToken, code } });
}

export function register(input: RegisterRequest): Promise<UserProfile> {
  return apiFetch<UserProfile>('/auth/register', { method: 'POST', body: input, idempotencyKey: uuid() });
}

export function me(): Promise<UserProfile> {
  return apiFetch<UserProfile>('/auth/me');
}

export async function logout(): Promise<void> {
  try {
    await apiFetch<unknown>('/auth/logout', { method: 'POST' });
  } catch {
    // La déconnexion locale reste effectuée même si l'appel échoue.
  }
}

export function mfaSetup(): Promise<MfaSetupResponse> {
  return apiFetch<MfaSetupResponse>('/auth/mfa/setup', { method: 'POST' });
}

export function mfaConfirm(code: string): Promise<MfaConfirmResponse> {
  return apiFetch<MfaConfirmResponse>('/auth/mfa/confirm', { method: 'POST', body: { code } });
}

export function isMfaChallenge(res: LoginResponse): res is { mfaRequired: true; mfaToken: string } {
  return 'mfaRequired' in res;
}

export { tokenStore };
