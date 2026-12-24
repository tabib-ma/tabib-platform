import { RouterProvider } from 'react-router';
import { AppProviders } from './providers';
import { router } from './router';

/** Racine de l'application : fournisseurs (React Query, session, toasts) puis routeur. */
export function App() {
  return (
    <AppProviders>
      <RouterProvider router={router} />
    </AppProviders>
  );
}
