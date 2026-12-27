import { useFocusEffect, useNavigation } from 'expo-router';
import { useCallback, useEffect, useRef, useState } from 'react';
import { Platform } from 'react-native';
import { ApiError } from './api';
import { useSession } from './session';

const onScreen = new Set<() => unknown>();
/** 알림을 눌렀는데 이미 그 화면이면 옮겨갈 곳이 없어 옛 내용이 남는다. 지금 보이는 것을 모두 다시 부른다. */
export const refreshScreen = () => onScreen.forEach((reload) => reload());
export const useRefreshed = (reload: () => unknown) => useFocusEffect(useCallback(() => {
  onScreen.add(reload);
  return () => { onScreen.delete(reload); };
}, [reload]));

/**
 * 화면이 열릴 때와 다시 돌아왔을 때 불러오고, reload로 다시 부른다. 늦게 도착한 이전 응답은 버린다.
 * version이 바뀌어도 다시 부른다. evenLocked는 로그인과 상관없는 것을 볼 때만 쓴다.
 */
export function useLoad<T>(load: () => Promise<T>, { version, evenLocked }: { version?: number; evenLocked?: boolean } = {}) {
  const [data, setData] = useState<T>();
  const [failure, setFailure] = useState<Error>();
  const loadRef = useRef(load);
  loadRef.current = load;
  const locked = useSession().status === 'locked' && !evenLocked;
  const latest = useRef(0);
  const loading = useRef(false);

  const reload = useCallback(async () => {
    const call = ++latest.current;
    loading.current = true;
    try {
      const result = await loadRef.current();
      if (call === latest.current) {
        setData(result);
        setFailure(undefined);
      }
    } catch (e) {
      if (call === latest.current) setFailure(e as Error);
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
  }, [reload, locked, version]);
  useFocusEffect(useCallback(() => {
    if (!loading.current) void reload();
  }, [reload]));
  useRefreshed(reload);

  // 서버가 거절한 것이 아니라 연결이 안 된 것이면 다시 해볼 만하다
  const canRetry = !(failure instanceof ApiError && failure.status >= 400 && failure.status < 500);
  return { data, error: failure?.message, canRetry, reload };
}

/** 보내는 사이에 다른 화면으로 갔으면 옮기지 않는다. 거기서 쓰던 것을 두고 끌려가게 된다. */
export function useMoveIfHere() {
  const navigation = useNavigation();
  return (move: () => void) => {
    if (navigation.isFocused()) move();
  };
}

/** 버튼 하나의 전송 상태. 보내는 동안 busy라 두 번 눌리지 않는다. 여러 일을 함께 쓰면 doing을 넘긴다. 하던 일이 바뀌면 지난 오류를 지운다. */
export function useSubmit(doing?: string) {
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string>();
  const running = useRef(false);
  useEffect(() => setError(undefined), [doing]);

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

/** 웹에서 뒤로 가기를 누르면 앞 화면으로 가지 않고 창만 닫는다. 앱에서는 Modal의 onRequestClose가 한다. */
export function useBackToClose(onBack: (() => void) | undefined) {
  const latest = useRef(onBack);
  latest.current = onBack;
  useEffect(() => {
    if (Platform.OS !== 'web') return;
    // 같은 주소를 한 번 더 쌓아서, 뒤로 가도 이 화면에 머문다
    const stack = () => window.history.pushState(window.history.state, '');
    let open = true;
    const onPop = (e: Event) => {
      e.stopImmediatePropagation(); // 라우터보다 먼저 받아서, 화면이 바뀌지 않게 한다
      if (open && !latest.current) return stack(); // 보내는 중에는 닫지 않는다
      window.removeEventListener('popstate', onPop, true);
      if (open) {
        open = false;
        latest.current?.();
      }
    };
    stack();
    window.addEventListener('popstate', onPop, true);
    return () => {
      if (!open) return;
      // 버튼으로 닫았으면 쌓아둔 주소를 거둔다. 이때 오는 popstate도 onPop이 받아서 버린다
      open = false;
      window.history.back();
    };
  }, []);
}
