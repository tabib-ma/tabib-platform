import { Component, type ReactNode } from 'react';
import { WarningAmber } from '../shared/ui/icons';
import { Button } from '../shared/ui';

interface State {
  hasError: boolean;
}

/** Confine une erreur de rendu à son écran (docs/design/frontend.md). */
export class ErrorBoundary extends Component<{ children: ReactNode }, State> {
  state: State = { hasError: false };

  static getDerivedStateFromError(): State {
    return { hasError: true };
  }

  componentDidCatch(): void {
    // L'erreur est confinée à cet écran ; le report télémétrie sera branché plus tard.
  }

  render(): ReactNode {
    if (this.state.hasError) {
      return (
        <div className="empty">
          <WarningAmber className="empty-ic" size={40} />
          <h3>Une erreur est survenue sur cet écran</h3>
          <p className="muted" style={{ marginTop: 6 }}>Vous pouvez réessayer sans perdre votre session.</p>
          <div style={{ marginTop: 16 }}>
            <Button onClick={() => this.setState({ hasError: false })}>Réessayer</Button>
          </div>
        </div>
      );
    }
    return this.props.children;
  }
}
