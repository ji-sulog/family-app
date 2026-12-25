import { createContext, type ReactNode, useContext, useEffect, useMemo } from 'react';
import { AppState } from 'react-native';
import { api, type UnreadLetters } from './api';
import { useLoad } from './hooks';
import { useSession } from './session';

const POLL_MS = 15_000;
const UnreadContext = createContext<{ unread?: UnreadLetters; reload: () => Promise<void> }>({ reload: async () => {} });

export const useUnreadLetters = () => useContext(UnreadContext);

/** 홈과 탭의 숫자가 같은 값을 본다. shortcut: 푸시 알림이 없어 15초마다 확인한다. 푸시를 붙이면 없앤다. */
export function UnreadLettersProvider({ children }: { children: ReactNode }) {
  const { data: unread, reload } = useLoad(api.unreadLetters);
  const locked = useSession().status === 'locked';

  useEffect(() => {
    if (locked) return;
    const check = () => {
      if (AppState.currentState === 'active') void reload();
    };
    const timer = setInterval(check, POLL_MS);
    const appState = AppState.addEventListener('change', check);
    return () => {
      clearInterval(timer);
      appState.remove();
    };
  }, [reload, locked]);

  const value = useMemo(() => ({ unread, reload }), [unread, reload]);
  return <UnreadContext.Provider value={value}>{children}</UnreadContext.Provider>;
}
