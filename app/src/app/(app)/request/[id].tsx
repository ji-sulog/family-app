import { useLocalSearchParams, useRouter } from 'expo-router';
import { StyleSheet, View } from 'react-native';
import { api, type FamilyRequest } from '../../../api';
import { ApprovalBox } from '../../../components/Approval';
import { useDecide } from '../../../components/DecisionSheet';
import { TYPE } from '../../../components/RequestCard';
import { Button, Card, LoadState, Notice, Screen, Section, Sub, TextLink } from '../../../components/ui';
import { dateTime, won } from '../../../format';
import { useLoad } from '../../../hooks';
import { useRequests } from '../../../requests';
import { useMe } from '../../../session';
import { colors } from '../../../theme';
import { Text } from '../../../components/Text';

const RULE = {
  ALLOWANCE: '부모님 중 한 분이 승인하면 통과돼요.',
  VISIBILITY: '부모님 중 한 분이 승인하면 바로 넓어져요.',
  AGENDA: '고른 사람이 모두 승인해야 통과돼요. 한 명이라도 반려하면 끝나요.',
};
const APPROVED_FOR_PARENT = {
  ALLOWANCE: '승인한 달의 용돈에 더해졌어요. 돈은 쓰던 앱에서 보내주세요.',
  VISIBILITY: '이제 가족의 모든 지출을 함께 봐요.',
  AGENDA: '모두 같은 마음이네요.',
};
const APPROVED_FOR_CHILD = {
  ...APPROVED_FOR_PARENT,
  ALLOWANCE: '승인한 달의 내 용돈에 더해졌어요. 돈은 부모님이 따로 보내주실 거예요.',
  VISIBILITY: '이제 모든 지출을 볼 수 있어요.',
};
const FORM = { ALLOWANCE: 'allowance', VISIBILITY: 'visibility', AGENDA: 'agenda' };
const STATUS = { PENDING: '기다리는 중', APPROVED: '승인됐어요', REJECTED: '반려됐어요' };

export default function RequestScreen() {
  const id = Number(useLocalSearchParams<{ id: string }>().id);
  const router = useRouter();
  const { data: list, reload: reloadList, isMyTurn, canRetry } = useRequests();
  const loaded = useLoad(() => api.request(id));
  const decide = useDecide();
  const { isParent } = useMe();
  // 목록이 15초마다 새로워지므로 목록에 있으면 그쪽을 쓴다
  const r: FamilyRequest | undefined = list?.find((item) => item.id === id) ?? loaded.data;
  const reload = async () => { await Promise.all([loaded.reload(), reloadList()]); };

  if (!r) {
    return (
      <Screen title="요청" back="/requests"><LoadState loaded={false} error={loaded.error} onRetry={reload} /></Screen>
    );
  }
  const next = list?.find((item) => item.previousRequestId === r.id);
  const comments = r.approvers.filter((a) => a.decision && a.comment);

  return (
    <Screen title={r.amount != null ? won(r.amount) : r.title} back="/requests" onRefresh={reload}
      sub={`${r.requesterName} · ${TYPE[r.type].label} · ${STATUS[r.status]}`}
      footer={isMyTurn(r) ? (
        <>
          <Button kind="plain" label="반려" onPress={() => decide(r, 'REJECTED')} />
          <Button label="승인" onPress={() => decide(r, 'APPROVED')} />
        </>
      ) : canRetry(r) ? (
        <Button label="고쳐서 다시 올리기" onPress={() => router.push(`/new/${FORM[r.type]}?previous=${r.id}`)} />
      ) : undefined}
    >
      {r.status === 'APPROVED' && (
        <Notice mood="yay" title="도장 꾹! 승인됐어요"
          text={(isParent ? APPROVED_FOR_PARENT : APPROVED_FOR_CHILD)[r.type]} />
      )}
      {canRetry(r) && <Notice mood="oops" title="이번에는 반려됐어요" text="이유를 읽어보고 고쳐서 다시 올릴 수 있어요." />}

      <View style={{ gap: 10 }}>
        <ApprovalBox request={r} />
        {r.status === 'PENDING' && <Sub>{RULE[r.type]}</Sub>}
      </View>

      <Section title={r.type === 'ALLOWANCE' ? '어디에 쓰나요' : '이유'}>
        <Card>
          <Text style={styles.reason}>{r.reason}</Text>
          {r.neededBy && <Text style={styles.due}>{dateTime(r.neededBy)}까지 필요해요</Text>}
          <Sub>{dateTime(r.createdAt)}에 올림</Sub>
        </Card>
      </Section>

      {comments.length > 0 && (
        <Section title="한마디">
          {comments.map((a) => (
            <Card key={a.memberId}>
              <Text style={styles.reason}>{a.comment}</Text>
              <Sub>{a.name} · {a.decision === 'APPROVED' ? '승인' : '반려'} · {dateTime(a.decidedAt!)}</Sub>
            </Card>
          ))}
        </Section>
      )}

      {(r.previousRequestId || next) && (
        <View style={{ gap: 12 }}>
          {r.previousRequestId && <TextLink label="앞서 반려된 요청 보기" onPress={() => router.push(`/request/${r.previousRequestId}`)} />}
          {next && <TextLink label="다시 올린 요청 보기" onPress={() => router.push(`/request/${next.id}`)} />}
        </View>
      )}
    </Screen>
  );
}

const styles = StyleSheet.create({
  reason: { color: colors.ink, fontSize: 17, lineHeight: 26 },
  due: { color: colors.ink, fontSize: 15, fontWeight: '700' },
});
