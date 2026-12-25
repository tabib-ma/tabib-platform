import { Link } from 'react-router';
import { Explore } from '../shared/ui/icons';

export function NotFound() {
  return (
    <div className="main-area">
      <div className="container">
        <div className="empty">
          <Explore className="empty-ic" size={44} />
          <h3>Page introuvable</h3>
          <p className="muted" style={{ marginTop: 6 }}>Le lien que vous avez suivi n'existe pas ou a changé.</p>
          <div style={{ marginTop: 16 }}>
            <Link to="/" className="btn btn-primary">Revenir à l'accueil</Link>
          </div>
        </div>
      </div>
    </div>
  );
}
