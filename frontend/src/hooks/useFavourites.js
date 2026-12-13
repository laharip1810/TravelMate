import { useCallback, useEffect, useState } from 'react';
import { favouriteApi } from '../api';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';

/** Saved places for the signed-in user, with an optimistic toggle. */
export function useFavourites(type = 'DESTINATION') {
  const { isAuthenticated } = useAuth();
  const toast = useToast();
  const [ids, setIds] = useState(new Set());
  useEffect(() => {
    if (!isAuthenticated) return;
    favouriteApi.list().then((list) => setIds(new Set(list.filter((f) => f.targetType === type).map((f) => f.targetId)))).catch(() => {});
  }, [isAuthenticated, type]);
  const toggle = useCallback(async (item) => {
    if (!isAuthenticated) { toast.info('Sign in to save places to your journal'); return; }
    const on = ids.has(item.id);
    setIds((prev) => { const n = new Set(prev); on ? n.delete(item.id) : n.add(item.id); return n; });
    try {
      if (on) await favouriteApi.remove(type, item.id); else await favouriteApi.add(type, item.id);
      toast.success(on ? 'Removed from saved places' : `Saved ${item.name}`);
    } catch (e) {
      setIds((prev) => { const n = new Set(prev); on ? n.add(item.id) : n.delete(item.id); return n; });
      toast.error(e);
    }
  }, [ids, isAuthenticated, toast, type]);
  return { ids, toggle, isAuthenticated };
}
