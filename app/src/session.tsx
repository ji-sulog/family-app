import { createContext, type ReactNode, useCallback, useContext, useEffect, useMemo, useRef, useState } from 'react';
import { api, ApiError, type Me, setOnExpired } from './api';

type Session = {
  status: 'loading' | 'guest' | 'ready' | 'error';
  me: Me | null;
  error?: string;
  /** 로그인하거나 로그아웃한 뒤 내가 누구인지 다시 읽는다. */
  refresh: () => Promise<void>;
};

const SessionContext = createContext<Session | null>(null);

export function SessionProvider({ children }: { children: ReactNode }) {
  const [state, setState] = useState<Omit<Session, 'refresh'>>({ status: 'loading', me: null });

  const refresh = useCallback(async () => {
    try {
      setState({ status: 'ready', me: await api.me() });
    } catch (e) {
      const guest = e instanceof ApiError && e.status === 401;
      setState({ status: guest ? 'guest' : 'error', me: null, error: (e as Error).message });
    }
  }, []);

  useEffect(() => {
    setOnExpired(() => setState({ status: 'guest', me: null }));
    void refresh();
  }, [refresh]);

  const value = useMemo(() => ({ ...state, refresh }), [state, refresh]);
  return <SessionContext.Provider value={value}>{children}</SessionContext.Provider>;
}

export function useSession(): Session {
  const session = useContext(SessionContext);
  if (!session) throw new Error('SessionProvider가 없다');
  return session;
}

/** 로그인한 화면에서만 쓴다. */
export function useMe(): Me & { isParent: boolean } {
  const { me } = useSession();
  // 로그아웃하는 순간 사라지기 직전의 화면이 한 번 더 그려질 수 있어, 마지막으로 알던 사람을 쓴다
  const last = useRef(me);
  if (me) last.current = me;
  if (!last.current) throw new Error('로그인한 화면이 아니다');
  return { ...last.current, isParent: last.current.role === 'PARENT' };
}
