/** Types d'échange de l'API, alignés sur contracts/ (schémas JSON de Touré). */

export type Role = 'PATIENT' | 'DOCTOR' | 'ADMIN';
export type UserStatus = 'ACTIVE' | 'DISABLED';

export interface UserProfile {
  id: string;
  email: string;
  firstName: string;
  lastName: string;
  roles: Role[];
  status: UserStatus;
  mfaEnabled: boolean;
  createdAt: string;
}

export interface UserPage {
  content: UserProfile[];
  page: number;
  size: number;
  totalElements: number;
}

export interface TokenResponse {
  accessToken: string;
  tokenType: 'Bearer';
  expiresIn: number;
}

export interface MfaChallenge {
  mfaRequired: true;
  mfaToken: string;
}

export type LoginResponse = TokenResponse | MfaChallenge;

export interface RegisterRequest {
  email: string;
  password: string; // gitleaks:allow (champ du contrat, pas un secret)
  firstName: string;
  lastName: string;
  role: 'PATIENT' | 'DOCTOR';
  phone?: string;
}

export interface MfaSetupResponse {
  qrCodePngBase64: string;
  manualEntryKey: string;
}

export interface MfaConfirmResponse {
  recoveryCodes: string[];
}

/* Médecins */
export type ConsultationMode = 'VIDEO' | 'IN_PERSON' | 'BOTH';

export interface Specialty {
  code: string;
  name: string;
}

export interface DoctorCard {
  id: string;
  displayName: string;
  specialties: Specialty[];
  consultationMode: ConsultationMode;
  slotDurationMinutes: number;
}

export interface DoctorPage {
  content: DoctorCard[];
  page: number;
  size: number;
  totalElements: number;
}

export interface DoctorProfile extends DoctorCard {
  bio: string | null;
}

export type VerificationStatus = 'PENDING_REVIEW' | 'VERIFIED' | 'REJECTED' | 'DEACTIVATED';

export interface DoctorMe extends DoctorProfile {
  licenseNumber: string;
  verificationStatus: VerificationStatus;
  version: number;
}

/** Contrat : contracts/http/doctor/doctor-verification-page.schema.json */
export interface DoctorVerificationPage {
  content: DoctorMe[];
  page: number;
  size: number;
  totalElements: number;
}

export interface SlotTime {
  startAt: string;
  endAt: string;
}

export interface AvailableSlots {
  doctorId: string;
  slotDurationMinutes: number;
  slots: SlotTime[];
}

export interface BookedSlots {
  doctorId: string;
  slots: SlotTime[];
}

export type DayOfWeek =
  | 'MONDAY'
  | 'TUESDAY'
  | 'WEDNESDAY'
  | 'THURSDAY'
  | 'FRIDAY'
  | 'SATURDAY'
  | 'SUNDAY';

export interface WeeklySlot {
  dayOfWeek: DayOfWeek;
  start: string;
  end: string;
}

export interface Absence {
  id: string;
  from: string;
  to: string;
  reason?: string | null;
}

export interface Schedule {
  doctorId: string;
  version: number;
  timezone: string;
  slotDurationMinutes: number;
  weeklySlots: WeeklySlot[];
  absences: Absence[];
}

export interface UpdateProfileRequest {
  displayName: string;
  bio?: string;
  licenseNumber: string;
  specialtyCodes: string[];
  consultationMode: ConsultationMode;
}

export interface ScheduleRequest {
  timezone: string;
  slotDurationMinutes: number;
  weeklySlots: WeeklySlot[];
}

export interface AbsenceRequest {
  from: string;
  to: string;
  reason?: string;
}

export interface SpecialtyRequest {
  code: string;
  name: string;
  active?: boolean;
}

/* Rendez-vous */
export type AppointmentStatus =
  | 'PENDING'
  | 'CONFIRMED'
  | 'REJECTED'
  | 'CANCELLED'
  | 'IN_PROGRESS'
  | 'COMPLETED'
  | 'NO_SHOW';

export interface AppointmentView {
  id: string;
  patientId: string;
  doctorId: string;
  doctorName?: string | null;
  startAt: string;
  endAt: string;
  status: AppointmentStatus;
  createdAt: string;
}

export interface AppointmentDetail extends AppointmentView {
  reason: string | null;
  cancelReason: string | null;
}

export interface AppointmentPage {
  content: AppointmentView[];
  page: number;
  size: number;
  totalElements: number;
}

export interface ConsultationJoin {
  roomUrl: string;
  availableUntil: string;
}

export type StatusCounts = Partial<Record<AppointmentStatus, number>>;

export interface AppointmentStats {
  from: string;
  to: string;
  days: Array<{ day: string; counts: StatusCounts }>;
}

export interface BookAppointmentRequest {
  doctorId: string;
  startAt: string;
  reason?: string;
}

/* Assistant */
export type Confidence = 'LOW' | 'MEDIUM' | 'HIGH';

export interface OrientationEmergency {
  emergency: true;
  message: string;
  emergencyNumber: '141';
  disclaimer: string;
}

export interface OrientationSpecialty {
  emergency: false;
  specialty: Specialty;
  confidence: Confidence;
  explanation: string;
  doctors: DoctorCard[];
  disclaimer: string;
}

export type OrientationResponse = OrientationEmergency | OrientationSpecialty;
