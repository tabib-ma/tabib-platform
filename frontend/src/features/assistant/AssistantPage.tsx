import { useState, type FormEvent } from 'react';
import { useMutation } from '@tanstack/react-query';
import { Link } from 'react-router';
import { PhoneEnabled, QuestionAnswer, Search, Send } from '../../shared/ui/icons';
import { ApiError } from '../../shared/api';
import type { OrientationResponse } from '../../shared/api/types';
import { Alert, Button, Card, Field, PageHeader, Textarea } from '../../shared/ui';
import { DoctorCard } from '../doctors/components';
import { orient } from './api';

const EXAMPLES = [
  "J'ai des maux de tête et je me sens très fatigué depuis une semaine.",
  "Mon enfant a de la fièvre et tousse beaucoup.",
  "J'ai des boutons sur le visage qui ne partent pas.",
];

const CONFIDENCE_LABEL: Record<string, string> = { LOW: 'confiance faible', MEDIUM: 'confiance moyenne', HIGH: 'confiance élevée' };

export function AssistantPage() {
  const [question, setQuestion] = useState('');
  const [error, setError] = useState('');
  const mutation = useMutation<OrientationResponse, unknown, string>({ mutationFn: (q: string) => orient(q) });

  async function submit(e: FormEvent) {
    e.preventDefault();
    setError('');
    try {
      await mutation.mutateAsync(question);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Assistant indisponible pour le moment.');
    }
  }

  const unavailable = mutation.error instanceof ApiError && mutation.error.code === 'ASSIST_UNAVAILABLE';
  const result = mutation.data;

  return (
    <div className="stack">
      <PageHeader title="Assistant d'orientation" subtitle="Décrivez votre besoin, nous vous orientons vers la bonne spécialité." />

      <Card className="card-pad">
        <form className="stack" onSubmit={submit}>
          <Field label="Que ressentez vous ?" hint="Quelques phrases suffisent (dix caractères minimum). Vos mots restent confidentiels.">
            <Textarea value={question} onChange={(e) => setQuestion(e.target.value)} placeholder="Par exemple : depuis trois jours j'ai mal à la gorge et du mal à avaler." style={{ minHeight: 130 }} />
          </Field>
          <div className="row-wrap">
            {EXAMPLES.map((ex) => (
              <button type="button" key={ex} className="badge" onClick={() => setQuestion(ex)} style={{ cursor: 'pointer' }}>
                {ex.length > 42 ? ex.slice(0, 42) + '…' : ex}
              </button>
            ))}
          </div>
          <div>
            <Button type="submit" icon={Send} loading={mutation.isPending} disabled={question.trim().length < 10}>Obtenir une orientation</Button>
          </div>
        </form>
      </Card>

      {error ? <Alert variant="danger">{error}</Alert> : null}
      {unavailable ? (
        <div><Link to="/app/medecins" className="btn btn-primary"><Search size={20} /> Chercher par spécialité</Link></div>
      ) : null}

      {result?.emergency === true ? (
        <Card className="card-pad">
          <div className="alert alert-danger">
            <PhoneEnabled className="alert-ic" size={22} />
            <div>
              <strong>Situation possiblement urgente</strong>
              <span>{result.message}</span>
              <div style={{ marginTop: 10 }}>
                <a className="btn btn-danger" href={`tel:${result.emergencyNumber}`}><PhoneEnabled size={20} /> Appeler le {result.emergencyNumber}</a>
              </div>
            </div>
          </div>
          <p className="muted" style={{ fontSize: 13, marginTop: 10 }}>{result.disclaimer}</p>
        </Card>
      ) : null}

      {result?.emergency === false ? (
        <div className="stack">
          <Alert variant="success" title={`Spécialité suggérée : ${result.specialty.name} (${CONFIDENCE_LABEL[result.confidence] ?? ''})`}>{result.explanation}</Alert>
          <div className="grid grid-2">
            {result.doctors.map((d) => <DoctorCard key={d.id} doctor={d} />)}
          </div>
          <Card className="card-pad">
            <div className="spread">
              <div className="row"><QuestionAnswer size={20} color="var(--muted)" /><span className="muted">Vous préférez chercher par vous même ?</span></div>
              <Link to="/app/medecins" className="btn btn-soft btn-sm"><Search size={20} /> Voir tous les médecins</Link>
            </div>
          </Card>
          <p className="muted" style={{ fontSize: 13 }}>{result.disclaimer}</p>
        </div>
      ) : null}
    </div>
  );
}
