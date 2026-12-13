import { createContext, useCallback, useContext, useMemo, useState } from 'react';
import { CheckCircle2, AlertTriangle, XCircle, X, Info } from 'lucide-react';

const ToastContext = createContext(null);
let nextId = 1;

export function ToastProvider({ children }) {
  const [toasts, setToasts] = useState([]);

  const dismiss = useCallback((id) => setToasts((t) => t.filter((x) => x.id !== id)), []);
  const push = useCallback((type, message, timeout = 4500) => {
    const id = nextId++;
    setToasts((t) => [...t.slice(-3), { id, type, message }]);
    if (timeout) setTimeout(() => dismiss(id), timeout);
  }, [dismiss]);

  const api = useMemo(() => ({
    success: (m) => push('success', m),
    error: (m) => push('error', typeof m === 'string' ? m : m?.message || 'Something went wrong', 6500),
    warning: (m) => push('warning', m, 6500),
    info: (m) => push('info', m),
  }), [push]);

  const icon = { success: CheckCircle2, error: XCircle, warning: AlertTriangle, info: Info };

  return (
    <ToastContext.Provider value={api}>
      {children}
      <div className="toast-stack" role="status" aria-live="polite">
        {toasts.map((t) => {
          const Icon = icon[t.type];
          return (
            <div key={t.id} className={`toast ${t.type}`}>
              <Icon size={18} className="toast-icon" />
              <span>{t.message}</span>
              <button onClick={() => dismiss(t.id)} aria-label="Dismiss"><X size={16} /></button>
            </div>
          );
        })}
      </div>
    </ToastContext.Provider>
  );
}

export function useToast() {
  const ctx = useContext(ToastContext);
  if (!ctx) throw new Error('useToast must be used inside ToastProvider');
  return ctx;
}
