import { useFocusEffect } from 'expo-router';
import { useCallback, useEffect, useRef, useState } from 'react';
import { ApiError } from './api';
import { useSession } from './session';

/** 화면이 열릴 때와 다시 돌아왔을 때 불러오고, reload로 다시 부른다. 늦게 도착한 이전 응답은 버린다. */
export function useLoad<T>(load: () => Promise<T>) {
  const [data, setData] = useState<T>();
  const [error, setError] = useState<string>();
  const loadRef = useRef(load);
  loadRef.current = load;
  const locked = useSession().status === 'locked';
  const latest = useRef(0);
  const loading = useRef(false);

  const reload = useCallback(async () => {
    const call = ++latest.current;
    loading.current = true;
    try {
      const result = await loadRef.current();
      if (call === latest.current) {
        setData(result);
        setError(undefined);
      }
    } catch (e) {
      if (call === latest.current) setError((e as Error).message);
    } finally {
      if (call === latest.current) loading.current = false;
    }
  }, []);

  // 로그인 직후의 첫 화면에는 포커스 이벤트가 오지 않아, 열릴 때는 따로 부른다. 잠금을 풀었을 때도 다시 부른다.
  useEffect(() => {
    if (locked) return;
    void reload();
    return () => {
      latest.current++;
    };
  }, [reload, locked]);
  useFocusEffect(useCallback(() => {
    if (!loading.current) void reload();
  }, [reload]));

  return { data, error, reload, setData };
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
      setError(e instanceof ApiError && e.status === 423 ? '잠겨 있어서 보내지 못했어요. 다시 눌러주세요.' : (e as Error).message);
    } finally {
      running.current = false;
      setBusy(false);
    }
  }

  return { busy, error, submit };
}
