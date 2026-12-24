/* eslint-disable react-refresh/only-export-components -- hook/util co-localisé avec des composants */
import { Link } from 'react-router';
import { Clock, Video } from 'lucide-react';
import type { ConsultationMode, DoctorCard as DoctorCardDto } from '../../shared/api/types';
import { Avatar, Badge, Card } from '../../shared/ui';

export function modeLabel(mode: ConsultationMode): string {
  if (mode === 'VIDEO') return 'Téléconsultation';
  if (mode === 'IN_PERSON') return 'En cabinet';
  return 'Vidéo ou cabinet';
}

export function specialtyNames(doctor: DoctorCardDto): string {
  return doctor.specialties.map((s) => s.name).join(', ');
}

export function DoctorCard({ doctor }: { doctor: DoctorCardDto }) {
  return (
    <Card className="card-pad card-lift">
      <div className="stack">
        <div className="row" style={{ alignItems: 'flex-start' }}>
          <Avatar name={doctor.displayName} large />
          <div className="grow">
            <div className="spread">
              <h3 style={{ fontSize: 17 }}>{doctor.displayName}</h3>
              <Badge variant="accent">Vérifié</Badge>
            </div>
            <div className="muted" style={{ fontSize: 14, marginTop: 2 }}>{specialtyNames(doctor)}</div>
            <div className="row muted" style={{ fontSize: 13.5, marginTop: 6, gap: 12 }}>
              <span className="row" style={{ gap: 6 }}><Video size={15} /> {modeLabel(doctor.consultationMode)}</span>
              <span className="row" style={{ gap: 6 }}><Clock size={15} /> {doctor.slotDurationMinutes} min</span>
            </div>
          </div>
        </div>
        <div className="spread">
          <span />
          <Link to={`/app/medecins/${doctor.id}`} className="btn btn-soft btn-sm">Voir les créneaux</Link>
        </div>
      </div>
    </Card>
  );
}
