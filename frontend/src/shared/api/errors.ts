/** Table unique code -> message, alignée sur contracts/errors/*.json. Le front lit le code, jamais le texte serveur. */

export const ERROR_MESSAGES: Record<string, string> = {
  // common
  COMMON_VALIDATION_FAILED: 'Certains champs sont invalides. Vérifiez votre saisie.',
  COMMON_UNAUTHORIZED: 'Votre session a expiré. Reconnectez vous.',
  COMMON_FORBIDDEN: "Vous n'avez pas les droits pour cette action.",
  COMMON_MFA_REQUIRED: "Cette action exige la double authentification. Activez la depuis votre profil.",
  COMMON_ROUTE_NOT_FOUND: 'Ressource introuvable.',
  COMMON_RATE_LIMITED: 'Trop de tentatives. Patientez un instant.',
  COMMON_IDEMPOTENCY_KEY_REQUIRED: 'Requête invalide. Réessayez.',
  COMMON_IDEMPOTENCY_KEY_REUSED: 'Requête déjà envoyée avec un contenu différent.',
  COMMON_IDEMPOTENCY_IN_PROGRESS: 'Requête déjà en cours. Patientez.',
  COMMON_INTERNAL_ERROR: 'Une erreur interne est survenue. Réessayez plus tard.',
  COMMON_SERVICE_UNAVAILABLE: 'Service momentanément indisponible. Réessayez plus tard.',
  COMMON_TIMEOUT: 'Le service a mis trop de temps à répondre. Réessayez.',

  // auth
  AUTH_INVALID_CREDENTIALS: 'Identifiants incorrects.',
  AUTH_ACCOUNT_LOCKED: 'Trop de tentatives. Connexion bloquée quinze minutes.',
  AUTH_EMAIL_TAKEN: 'Cet email est déjà inscrit.',
  AUTH_WEAK_PASSWORD: 'Mot de passe trop faible (au moins douze caractères).',
  AUTH_MFA_INVALID_CODE: 'Code de vérification incorrect.',
  AUTH_MFA_TOKEN_EXPIRED: 'Délai dépassé. Reconnectez vous.',
  AUTH_MFA_ALREADY_ENABLED: 'La double authentification est déjà active.',
  AUTH_REFRESH_INVALID: 'Votre session a expiré. Reconnectez vous.',
  AUTH_REFRESH_REUSED: 'Session invalide. Reconnectez vous.',
  AUTH_USER_NOT_FOUND: 'Utilisateur introuvable.',
  AUTH_CANNOT_DISABLE_SELF: 'Vous ne pouvez pas désactiver votre propre compte.',

  // doctor
  DOC_NOT_FOUND: 'Médecin introuvable.',
  DOC_PROFILE_NOT_FOUND: "Votre fiche médecin n'est pas encore prête. Réessayez dans un instant.",
  DOC_SCHEDULE_OVERLAP: 'Deux plages horaires se chevauchent.',
  DOC_SCHEDULE_INVALID: 'Horaire invalide : fin avant début ou plage trop courte.',
  DOC_ABSENCE_INVALID: 'Absence invalide ou dans le passé.',
  DOC_SLOTS_RANGE_TOO_LONG: 'Intervalle demandé trop long (quatorze jours maximum).',
  DOC_SPECIALTY_UNKNOWN: 'Spécialité inconnue ou inactive.',
  DOC_SPECIALTY_TAKEN: 'Ce code ou ce nom de spécialité existe déjà.',
  DOC_SPECIALTY_IN_USE: 'Spécialité utilisée par un médecin : suppression impossible.',
  DOC_ILLEGAL_VERIFICATION: 'Transition de vérification impossible depuis cet état.',
  DOC_VERSION_CONFLICT: 'Fiche modifiée entre temps. Rechargez puis réessayez.',

  // appointment
  APPT_SLOT_TAKEN: 'Ce créneau vient d\'être réservé. Choisissez en un autre.',
  APPT_SLOT_IN_PAST: 'Ce créneau est déjà passé.',
  APPT_DOCTOR_UNAVAILABLE: "Le médecin n'est pas disponible sur ce créneau.",
  APPT_PATIENT_OVERLAP: 'Vous avez déjà un rendez-vous sur ce créneau.',
  APPT_NOT_FOUND: 'Rendez-vous introuvable.',
  APPT_FORBIDDEN: "Vous n'êtes pas autorisé pour cette action.",
  APPT_ILLEGAL_TRANSITION: "Action impossible depuis l'état actuel du rendez-vous.",
  APPT_CANCELLATION_TOO_LATE: 'Annulation trop tardive pour ce rendez-vous confirmé.',
  APPT_REJECTION_REASON_REQUIRED: 'Un motif est obligatoire pour refuser.',
  APPT_OUTSIDE_CONSULTATION_WINDOW: 'Hors de la fenêtre de téléconsultation (dix minutes avant à trente minutes après).',

  // assistant
  ASSIST_QUESTION_INVALID: 'Décrivez votre besoin en quelques phrases (dix caractères minimum).',
  ASSIST_UNAVAILABLE: "L'assistant est momentanément indisponible. Cherchez par spécialité.",
};

export function messageForCode(code: string): string {
  return ERROR_MESSAGES[code] ?? 'Une erreur est survenue. Réessayez.';
}
