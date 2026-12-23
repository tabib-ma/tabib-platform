/**
 * Conformité des types du front aux contrats (contracts/openapi/*).
 * Les types de ./gen sont générés depuis les contrats (source de vérité). Si un contrat
 * change, la régénération modifie ./gen et ces assertions cassent le typecheck tant que le
 * front n'est pas réaligné. Fichier uniquement typé : aucun code exécuté.
 */
import type { components as AuthContracts } from './generated/auth';
import type { components as DoctorContracts } from './generated/doctor';
import type { components as AppointmentContracts } from './generated/appointment';
import type { components as AssistantContracts } from './generated/assistant';
import type { BookAppointmentRequest, RegisterRequest, Specialty } from './types';

type Expect<T extends true> = T;
type Extends<A, B> = A extends B ? true : false;

type LoginBody = { email: string; password: string }; // gitleaks:allow (champ du contrat)

/** Le front doit envoyer au moins ce que le contrat exige, et lire ce qu'il renvoie. */
export type ContractConformance = [
  Expect<Extends<LoginBody, AuthContracts['schemas']['login-request.schema']>>,
  Expect<Extends<RegisterRequest, AuthContracts['schemas']['register-request.schema']>>,
  Expect<Extends<BookAppointmentRequest, AppointmentContracts['schemas']['book-appointment-request.schema']>>,
  Expect<Extends<Specialty, DoctorContracts['schemas']['specialty.schema']>>,
  Expect<Extends<AssistantContracts['schemas']['orientation-request.schema'], { question: string }>>,
];
