import { useState } from 'react';
import { StyleSheet, Text } from 'react-native';
import type { FamilyRequest } from '../api';
import { dateTime, won } from '../format';
import { useLoad, useSession, useSubmit } from '../session';
import { Button, Card, colors, ErrorText, Field, Label, Row, Sub, Title } from '../ui';

const STATUS = {
  PENDING: { label: '기다리는 중', color: colors.sub },
  APPROVED: { label: '승인', color: colors.approved },
  REJECTED: { label: '반려', color: colors.rejected },
};

export function RequestList({ onRetry }: { onRetry: (request: FamilyRequest) => void }) {
  const { api, me } = useSession();
  const { data, error, reload } = useLoad(api.requests);

  const isMyTurn = (r: FamilyRequest) =>
    r.status === 'PENDING' && r.approvers.some((a) => a.memberId === me.id && !a.decision);
  const mine = data?.filter(isMyTurn) ?? [];
  const canRetry = (r: FamilyRequest) =>
    r.requesterId === me.id && r.status === 'REJECTED' && !data?.some((next) => next.previousRequestId === r.id);
  const others = data?.filter((r) => !isMyTurn(r)) ?? [];

  return (
    <>
      <Row>
        <Title>요청함 {mine.length > 0 ? `${mine.length}건` : ''}</Title>
        <Button kind="plain" label="새로고침" onPress={reload} />
      </Row>
      <ErrorText>{error}</ErrorText>
      {!data && !error && <Sub>불러오는 중이에요.</Sub>}
      {data?.length === 0 && <Sub>아직 올라온 요청이 없어요.</Sub>}
      {mine.map((r) => <RequestCard key={r.id} request={r} onDecided={reload} />)}
      {mine.length > 0 && others.length > 0 && <Label>지난 요청과 기다리는 요청</Label>}
      {others.map((r) => (
        <RequestCard key={r.id} request={r} onRetry={canRetry(r) ? onRetry : undefined} />
      ))}
    </>
  );
}

/** 요청 종류가 달라도 같은 카드에서 결정한다. */
function RequestCard({ request: r, onDecided, onRetry }: {
  request: FamilyRequest;
  onDecided?: () => Promise<void>;
  onRetry?: (request: FamilyRequest) => void;
}) {
  const { api } = useSession();
  const [comment, setComment] = useState('');
  const { busy, error, submit } = useSubmit();
  const status = STATUS[r.status];

  // 다른 사람이 먼저 결정했을 수 있으니 실패해도 목록은 다시 부른다
  const decide = (decision: 'APPROVED' | 'REJECTED') => submit(async () => {
    try {
      await api.decide(r.id, decision, comment);
    } finally {
      await onDecided?.();
    }
  });

  return (
    <Card>
      <Row>
        <Text style={styles.head}>{r.requesterName} · {r.title}{r.amount != null ? ` ${won(r.amount)}` : ''}</Text>
        <Text style={{ color: status.color, fontWeight: '700' }}>{status.label}</Text>
      </Row>
      <Text style={styles.reason}>{r.reason}</Text>
      {r.neededBy && <Sub>{dateTime(r.neededBy)}까지 필요해요</Sub>}
      <Sub>{dateTime(r.createdAt)}에 올림{r.previousRequestId ? ' · 다시 올린 요청' : ''}</Sub>
      {r.approvers.filter((a) => a.decision).map((a) => (
        <Sub key={a.memberId}>
          {a.name} {a.decision === 'APPROVED' ? '승인' : '반려'}{a.comment ? `: ${a.comment}` : ''}
        </Sub>
      ))}
      {r.type === 'AGENDA' && r.status === 'PENDING' && (
        <Sub>모두 승인해야 해요 · 남은 사람: {r.approvers.filter((a) => !a.decision).map((a) => a.name).join(', ')}</Sub>
      )}
      {onDecided && (
        <>
          <Field label="한마디 (반려할 때는 꼭 적어주세요)" value={comment} onChangeText={setComment} maxLength={500} />
          <Row>
            <Button kind="plain" label="반려" onPress={() => decide('REJECTED')} disabled={busy || !comment.trim()} />
            <Button label="승인" onPress={() => decide('APPROVED')} busy={busy} />
          </Row>
        </>
      )}
      <ErrorText>{error}</ErrorText>
      {onRetry && <Button kind="plain" label="다시 요청하기" onPress={() => onRetry(r)} />}
    </Card>
  );
}

const styles = StyleSheet.create({
  head: { flexGrow: 1, color: colors.text, fontSize: 17, fontWeight: '700' },
  reason: { color: colors.text, fontSize: 16, lineHeight: 23 },
});
