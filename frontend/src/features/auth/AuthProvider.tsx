/* eslint-disable react-refresh/only-export-components -- hook/util co-localisé avec des composants */
import { createContext, useCallback, useContext, useEffect, useMemo, useState, type ReactNode } from 'react';
import { useQueryClient } from '@tanstack/react-query';
import { onSessionExpired, refreshSession, tokenStore } from '../../shared/api';
import type { Role, UserProfile } from '../../shared/api/types';
import * as authApi from './api';
import type { LoginInput } from './api';

export type LoginOutcome = { user: UserProfile } | { mfaToken: string };

interface AuthContextValue {
  user: UserProfile | null;
  /** Vrai tant que la session n'a pas été cherchée au chargement de la page. */
  restoring: boolean;
  /** Vrai quand la session a pris fin sans que l'utilisateur se déconnecte. */
  expired: boolean;
  login: (input: LoginInput) => Promise<LoginOutcome>;
  completeMfa: (mfaToken: string, code: string) => Promise<UserProfile>;
  register: (input: {
    email: string;
    password: string; // gitleaks:allow (champ du contrat, pas un secret)
    firstName: string;
    lastName: string;
    role: 'PATIENT' | 'DOCTOR';
  }) => Promise<LoginOutcome>;
  logout: () => Promise<void>;
  refreshMe: () => Promise<void>;
  hasRole: (roles: Role[]) => boolean;
}

const AuthContext = createContext<AuthContextValue | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
  const queryClient = useQueryClient();
  const [user, setUser] = useState<UserProfile | null>(null);
  const [restoring, setRestoring] = useState(true);
  const [expired, setExpired] = useState(false);

  useEffect(
    () =>
      onSessionExpired(() => {
        setUser(null);
        setExpired(true);
        queryClient.clear();
      }),
    [queryClient],
  );

  // Le jeton d'accès vit en mémoire : après un rechargement, le cookie de rafraîchissement le redonne.
  useEffect(() => {
    let active = true;
    void (async () => {
      try {
        if (await refreshSession()) {
          const profile = await authApi.me();
          if (active) setUser((current) => current ?? profile);
        }
      } catch {
        // Pas de session valide : l'utilisateur se connecte.
      } finally {
        if (active) setRestoring(false);
      }
    })();
    return () => {
      active = false;
    };
  }, []);

  const finishWithToken = useCallback(async (accessToken: string): Promise<UserProfile> => {
    tokenStore.set(accessToken);
    const profile = await authApi.me();
    setUser(profile);
    setExpired(false);
    return profile;
  }, []);

  const login = useCallback(
    async (input: LoginInput): Promise<LoginOutcome> => {
      const res = await authApi.login(input);
      if (authApi.isMfaChallenge(res)) return { mfaToken: res.mfaToken };
      return { user: await finishWithToken(res.accessToken) };
    },
    [finishWithToken],
  );

  const completeMfa = useCallback(
    async (mfaToken: string, code: string) => {
      const res = await authApi.verifyMfa(mfaToken, code);
      return finishWithToken(res.accessToken);
    },
    [finishWithToken],
  );

  const register = useCallback(
    async (input: {
      email: string;
      password: string; // gitleaks:allow (champ du contrat, pas un secret)
      firstName: string;
      lastName: string;
      role: 'PATIENT' | 'DOCTOR';
    }): Promise<LoginOutcome> => {
      await authApi.register(input);
      const { email, password } = input;
      return login({ email, password });
    },
    [login],
  );

  const logout = useCallback(async () => {
    await authApi.logout();
    tokenStore.clear();
    setUser(null);
    setExpired(false);
    // Les données du compte précédent ne doivent pas rester pour le suivant.
    queryClient.clear();
  }, [queryClient]);

  const refreshMe = useCallback(async () => {
    const profile = await authApi.me();
    setUser(profile);
  }, []);

  const hasRole = useCallback((roles: Role[]) => (user ? user.roles.some((r) => roles.includes(r)) : false), [user]);

  const value = useMemo(
    () => ({ user, restoring, expired, login, completeMfa, register, logout, refreshMe, hasRole }),
    [user, restoring, expired, login, completeMfa, register, logout, refreshMe, hasRole],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth doit être utilisé dans AuthProvider');
  return ctx;
}
