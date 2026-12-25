import { useState } from 'react';
import type { FamilyRequest } from '../../../api';
import { RequestCard, TYPE } from '../../../components/RequestCard';
import { Chip, Empty, LoadState, Row, Screen, Section } from '../../../components/ui';
import { useRequests } from '../../../requests';

type Filter = 'ALL' | FamilyRequest['type'];
const FILTERS: Filter[] = ['ALL', 'ALLOWANCE', 'AGENDA', 'VISIBILITY'];

export default function RequestsScreen() {
  const { data, mine, error, reload, isMyTurn } = useRequests();
  const [filter, setFilter] = useState<Filter>('ALL');
  const picked = (r: FamilyRequest) => filter === 'ALL' || r.type === filter;
  const shown = data?.filter(picked) ?? [];
  const groups = [
    { title: '내가 결정할 차례', items: mine.filter(picked) },
    { title: '기다리는 중', items: shown.filter((r) => r.status === 'PENDING' && !isMyTurn(r)) },
    { title: '끝난 요청', items: shown.filter((r) => r.status !== 'PENDING') },
  ].filter((g) => g.items.length > 0);

  return (
    <Screen title="요청함" onRefresh={reload}>
      <Row>
        {FILTERS.map((f) => (
          <Chip key={f} role="tab" label={f === 'ALL' ? '전체' : TYPE[f].label} selected={filter === f} onPress={() => setFilter(f)} />
        ))}
      </Row>
      <LoadState loaded={!!data} error={error} onRetry={reload} />
      {groups.map((g) => (
        <Section key={g.title} title={`${g.title} ${g.items.length}`}>
          {g.items.map((r) => <RequestCard key={r.id} request={r} />)}
        </Section>
      ))}
      {data && shown.length === 0 && <Empty title="여기는 아직 비어 있어요">요청이 올라오면 이곳에 차곡차곡 모아둘게요.</Empty>}
    </Screen>
  );
}
