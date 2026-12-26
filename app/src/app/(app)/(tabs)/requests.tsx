import { useState } from 'react';
import type { FamilyRequest } from '../../../api';
import { RequestCard, TYPE } from '../../../components/RequestCard';
import { Button, Chip, Empty, LoadState, Row, Screen, Section } from '../../../components/ui';
import { useRequests } from '../../../requests';

type Filter = 'ALL' | FamilyRequest['type'];
/** 끝난 요청은 이만큼씩 펼친다. */
const PAGE = 20;
const FILTERS: Filter[] = ['ALL', 'ALLOWANCE', 'AGENDA', 'VISIBILITY', 'CLOSURE'];

export default function RequestsScreen() {
  const { data, mine, error, reload, isMyTurn } = useRequests();
  const [filter, setFilter] = useState<Filter>('ALL');
  const [count, setCount] = useState(PAGE);
  const picked = (r: FamilyRequest) => filter === 'ALL' || r.type === filter;
  const shown = data?.filter(picked) ?? [];
  // 서버는 끝난 요청을 최근 100건까지만 준다
  const finished = data?.filter((r) => r.status !== 'PENDING').length;
  const groups = [
    { title: '내가 결정할 차례', items: mine.filter(picked) },
    { title: '기다리는 중', items: shown.filter((r) => r.status === 'PENDING' && !isMyTurn(r)) },
    { title: finished === 100 ? '최근에 끝난 요청' : '끝난 요청', items: shown.filter((r) => r.status !== 'PENDING'), done: true },
  ].filter((g) => g.items.length > 0);

  return (
    <Screen title="요청함" onRefresh={reload}>
      <Row>
        {/* 탈퇴는 드문 일이라 있을 때만 보인다 */}
        {FILTERS.filter((f) => f !== 'CLOSURE' || data?.some((r) => r.type === f)).map((f) => (
          <Chip key={f} role="tab" label={f === 'ALL' ? '전체' : TYPE[f].label} selected={filter === f} onPress={() => { setFilter(f); setCount(PAGE); }} />
        ))}
      </Row>
      <LoadState loaded={!!data} error={error} onRetry={reload} />
      {groups.map((g) => (
        <Section key={g.title} title={`${g.title} ${g.items.length}`}>
          {(g.done ? g.items.slice(0, count) : g.items).map((r) => <RequestCard key={r.id} request={r} />)}
          {g.done && g.items.length > count && <Button kind="plain" label="지난 요청 더 보기" onPress={() => setCount((n) => n + PAGE)} />}
        </Section>
      ))}
      {data && shown.length === 0 && <Empty title="여기는 아직 비어 있어요">요청이 올라오면 이곳에 차곡차곡 모아둘게요.</Empty>}
    </Screen>
  );
}
