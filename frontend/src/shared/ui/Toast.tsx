/* eslint-disable react-refresh/only-export-components -- hook/util co-localisé avec des composants */
import { createContext, useCallback, useContext, useState, type ReactNode } from 'react';
import { Check, CircleAlert } from 'lucide-react';
import { cn } from '../lib';

type ToastKind = 'ok' | 'bad' | 'plain';
interface ToastItem {
  id: string;
  message: string;
  kind: ToastKind;
}

interface ToastApi {
  push: (message: string, kind?: ToastKind) => void;
}

const ToastContext = createContext<ToastApi | null>(null);

export function ToastProvider({ children }: { children: ReactNode }) {
  const [items, setItems] = useState<ToastItem[]>([]);

  const push = useCallback((message: string, kind: ToastKind = 'plain') => {
    const id = crypto.randomUUID();
    setItems((prev) => [...prev, { id, message, kind }]);
    setTimeout(() => setItems((prev) => prev.filter((t) => t.id !== id)), 3600);
  }, []);

  return (
    <ToastContext.Provider value={{ push }}>
      {children}
      <div className="toast-host">
        {items.map((t) => (
          <div key={t.id} className={cn('toast', t.kind !== 'plain' && t.kind)}>
            {t.kind === 'ok' ? <Check size={18} /> : t.kind === 'bad' ? <CircleAlert size={18} /> : null}
            <span>{t.message}</span>
          </div>
        ))}
      </div>
    </ToastContext.Provider>
  );
}

export function useToast(): ToastApi {
  const ctx = useContext(ToastContext);
  if (!ctx) throw new Error('useToast doit être utilisé dans ToastProvider');
  return ctx;
}
