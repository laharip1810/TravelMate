import { useLocation } from 'react-router-dom';

/** '/app' when rendered inside the signed-in shell, '' on public pages - keeps users in the same layout. */
export function useBase() {
  const { pathname } = useLocation();
  return pathname.startsWith('/app') ? '/app' : '';
}
