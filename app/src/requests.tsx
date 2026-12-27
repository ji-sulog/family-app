import { createContext, type ReactNode, useCallback, useContext, useEffect, useMemo, useRef, useState } from 'react';
import { AppState } from 'react-native';
import { api, type FamilyRequest, type Member } from './api';
import { useToast } from './components/Toast';
import { josa } from './format';
import { useRefreshed } from './hooks';
import { useMe, useSession } from './session';

type Requests = {
  data?: FamilyRequest[];
  family?: Member[];
  setFamily: (family: Member[]) => void;
  /** 우리 집 기록을 지우는 때. 탈퇴하기로 하지 않았으면 null */
  closesAt: string | null;
  error?: string;
  reload: () => Promise<void>;
  /** 내가 결정할 차례인 요청. 급한 것부터 보여주되, 보고 있는 동안 온 것은 맨 뒤에 붙여 누르려던 버튼이 밀리지 않게 한다. */
  mine: FamilyRequest[];
  /** 끝났는데 아직 열어보지 않은 내 요청 */
  results: FamilyRequest[];
  /** 내가 올렸고 아직 기다리는 요청 */
  waiting: FamilyRequest[];
  isMyTurn: (r: FamilyRequest) => boolean;
  /** 승인된 요청의 수. 승인되면 용돈과 볼 수 있는 살림이 바뀌므로, 살림 화면은 이 수가 바뀔 때 다시 불러온다. */
  approvedCount: number;
  /** 반려됐거나 거뒀고 아직 다시 올리지 않은 내 요청 */
  canRetry: (r: FamilyRequest) => boolean;
};

const POLL_MS = 15_000;
const due = (r: FamilyRequest) => (r.neededBy ? Date.parse(r.neededBy) : Number.MAX_SAFE_INTEGER);
/** 기한이 가까운 것부터. 기한이 없으면 그 뒤에 오래된 것부터 */
const byUrgency = (a: FamilyRequest, b: FamilyRequest) => due(a) - due(b) || a.id - b.id;

const RequestsContext = createContext<Requests | null>(null);

/** 홈, 요청함, 탭의 숫자, 상세가 같은 목록을 본다. 알림을 켜지 않은 기기도 있어 15초마다 확인한다. */
export function RequestsProvider({ children }: { children: ReactNode }) {
  const me = useMe();
  const toast = useToast();
  const [data, setData] = useState<FamilyRequest[]>();
  const [mine, setMine] = useState<FamilyRequest[]>([]);
  const [family, setFamilyState] = useState<Member[]>();
  const [closesAt, setClosesAt] = useState<string | null>(null);
  const locked = useSession().status === 'locked';
  const [error, setError] = useState<string>();
  const known = useRef<{ requests: FamilyRequest[]; family: Member[] }>(undefined);
  const latest = useRef(0);

  const isMyTurn = useCallback((r: FamilyRequest) =>
    r.status === 'PENDING' && r.approvers.some((a) => a.memberId === me.id && !a.decision), [me.id]);

  /** 등록하거나 고친 뒤 받은 최신 목록. 그 전에 보낸 요청이 늦게 도착해 덮지 않게 한다. */
  const setFamily = useCallback((next: Member[]) => {
    latest.current++;
    if (known.current) known.current.family = next;
    setFamilyState(next);
  }, []);

  const announceJoined = useCallback((before: Member[], after: Member[]) => {
    for (const m of after) {
      const old = before.find((b) => b.id === m.id);
      if (old && m.joinedAt && m.joinedAt !== old.joinedAt && m.id !== me.id) toast(`${josa(m.name, '이', '가')} 들어왔어요!`, 'yay');
    }
  }, [me.id, toast]);

  const announce = useCallback((before: FamilyRequest[], after: FamilyRequest[]) => {
    for (const r of after) {
      const old = before.find((b) => b.id === r.id);
      if (!old && isMyTurn(r)) toast(`${josa(r.requesterName, '이', '가')} 새 요청을 올렸어요`, 'hello');
      if (old?.status === 'PENDING' && r.status !== 'PENDING' && r.requesterId === me.id) {
        if (r.status === 'APPROVED') toast(`${r.title}, 승인됐어요!`, 'yay');
        if (r.status === 'REJECTED') toast(`${r.title}, 이번엔 거절됐어요`, 'oops');
      }
    }
  }, [isMyTurn, me.id, toast]);

  const load = useCallback(async (watching: boolean) => {
    const call = ++latest.current;
    try {
      const [next, nextFamily, closing] = await Promise.all([api.requests(), api.members(), api.closing()]);
      if (call !== latest.current) return;
      if (known.current) {
        announceJoined(known.current.family, nextFamily);
        announce(known.current.requests, next);
      }
      known.current = { requests: next, family: nextFamily };
      setData(next);
      setMine((old) => {
        const place = (r: FamilyRequest) => {
          const i = old.findIndex((o) => o.id === r.id);
          return i < 0 ? old.length : i;
        };
        const sorted = next.filter(isMyTurn).sort(byUrgency);
        return watching ? sorted.sort((a, b) => place(a) - place(b)) : sorted;
      });
      setFamilyState(nextFamily);
      setClosesAt(closing.closesAt);
      setError(undefined);
    } catch (e) {
      if (call === latest.current) setError((e as Error).message);
    }
  }, [announce, announceJoined, isMyTurn]);
  const reload = useCallback(() => load(false), [load]);
  useRefreshed(reload);

  useEffect(() => {
    if (locked) return;
    void reload();
    const timer = setInterval(() => {
      if (AppState.currentState === 'active') void load(true);
    }, POLL_MS);
    const appState = AppState.addEventListener('change', (state) => {
      if (state === 'active') void reload();
    });
    return () => {
      latest.current++;
      clearInterval(timer);
      appState.remove();
    };
  }, [load, reload, locked]);

  const value = useMemo(() => ({
    data,
    family,
    setFamily,
    closesAt,
    error,
    reload,
    isMyTurn,
    mine,
    results: data?.filter((r) => r.newResult) ?? [],
    waiting: data?.filter((r) => r.requesterId === me.id && r.status === 'PENDING') ?? [],
    approvedCount: data?.filter((r) => r.status === 'APPROVED').length ?? 0,
    canRetry: (r: FamilyRequest) =>
      r.requesterId === me.id && (r.status === 'REJECTED' || r.status === 'WITHDRAWN') && !data?.some((next) => next.previousRequestId === r.id),
  }), [data, mine, family, setFamily, closesAt, error, reload, isMyTurn, me.id]);

  return <RequestsContext.Provider value={value}>{children}</RequestsContext.Provider>;
}

export function useRequests(): Requests {
  const requests = useContext(RequestsContext);
  if (!requests) throw new Error('RequestsProvider가 없다');
  return requests;
}
