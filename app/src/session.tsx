import { createContext, type ReactNode, useCallback, useContext, useEffect, useMemo, useRef, useState } from 'react';
import { api, ApiError, type Me, setActingAs, setOnStopped } from './api';

type Session = {
  /** locked: 로그인은 되어 있지만 숫자 4자리를 넣어야 한다. */
  status: 'loading' | 'guest' | 'locked' | 'ready' | 'error';
  me: Me | null;
  error?: string;
  /** 스스로 나간 것이 아니라 쓰던 중에 끊겼다. 로그인 화면이 까닭을 알려준다. */
  stopped?: boolean;
  /** 로그인하거나 로그아웃한 뒤 내가 누구인지 다시 읽는다. */
  refresh: () => Promise<void>;
};

const SessionContext = createContext<Session | null>(null);

export function SessionProvider({ children }: { children: ReactNode }) {
  const [state, setState] = useState<Omit<Session, 'refresh'>>({ status: 'loading', me: null });

  const refresh = useCallback(async () => {
    try {
      const me = await api.me();
      setActingAs(me.id);
      setState({ status: 'ready', me });
    } catch (e) {
      const code = e instanceof ApiError ? e.status : 0;
      if (code === 423) return; // 아래의 setOnStopped가 이미 잠갔다
      setActingAs(null);
      setState({ status: code === 401 ? 'guest' : 'error', me: null, error: (e as Error).message });
    }
  }, []);

  useEffect(() => {
    // 잠겼을 때는 누구였는지 남겨둔다. 쓰던 화면을 가려두었다가 그대로 다시 보여준다.
    setOnStopped((status) => {
      if (status === 'switched') void refresh();
      else setState((now) => ({ status, me: status === 'locked' ? now.me : null, stopped: status === 'guest' && !!now.me }));
    });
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
