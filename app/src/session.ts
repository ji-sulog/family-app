import { createContext, useCallback, useContext, useEffect, useRef, useState } from 'react';
import type { Api, Member } from './api';

export type Session = { me: Member; family: Member[]; api: Api };

export const SessionContext = createContext<Session | null>(null);

export function useSession(): Session {
  const session = useContext(SessionContext);
  if (!session) throw new Error('SessionContext가 없다');
  return session;
}

/** 화면이 열릴 때 불러오고, reload로 다시 부른다. 늦게 도착한 이전 응답은 버린다. */
export function useLoad<T>(load: () => Promise<T>) {
  const [data, setData] = useState<T>();
  const [error, setError] = useState<string>();
  const loadRef = useRef(load);
  loadRef.current = load;
  const latest = useRef(0);

  const reload = useCallback(async () => {
    const call = ++latest.current;
    try {
      const result = await loadRef.current();
      if (call === latest.current) {
        setData(result);
        setError(undefined);
      }
    } catch (e) {
      if (call === latest.current) setError((e as Error).message);
    }
  }, []);

  useEffect(() => {
    void reload();
    return () => {
      latest.current++;
    };
  }, [reload]);

  return { data, error, reload };
}

/** 버튼 하나의 전송 상태. 보내는 동안 busy라 두 번 눌리지 않는다. */
export function useSubmit() {
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string>();
  const running = useRef(false);

  async function submit(action: () => Promise<unknown>) {
    if (running.current) return;
    running.current = true;
    setBusy(true);
    setError(undefined);
    try {
      await action();
    } catch (e) {
      setError((e as Error).message);
    } finally {
      running.current = false;
      setBusy(false);
    }
  }

  return { busy, error, submit };
}
