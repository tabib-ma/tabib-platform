/* eslint-disable react-refresh/only-export-components -- hook/util co-localisé avec des composants */
import { Link } from 'react-router';
import { VoiceChat, WatchLater } from '../../shared/ui/icons';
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
      <div className="stack" style={{ height: '100%' }}>
        <div className="row" style={{ alignItems: 'flex-start' }}>
          <Avatar name={doctor.displayName} large />
          <div className="grow">
            <div className="spread">
              <h3 style={{ fontSize: 17 }}>{doctor.displayName}</h3>
              <Badge variant="accent">Vérifié</Badge>
            </div>
            <div className="muted" style={{ fontSize: 14, marginTop: 2 }}>{specialtyNames(doctor)}</div>
            <div className="row-wrap" style={{ marginTop: 10, gap: 8 }}>
              <span className="badge"><VoiceChat size={16} /> {modeLabel(doctor.consultationMode)}</span>
              <span className="badge"><WatchLater size={16} /> {doctor.slotDurationMinutes} min</span>
            </div>
          </div>
        </div>
        <Link to={`/app/medecins/${doctor.id}`} className="btn btn-soft btn-block" style={{ marginTop: 'auto' }}>Voir les créneaux</Link>
      </div>
    </Card>
  );
}
