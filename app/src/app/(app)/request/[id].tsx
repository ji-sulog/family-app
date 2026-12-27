import { useLocalSearchParams, useRouter } from 'expo-router';
import { useEffect, useState } from 'react';
import { StyleSheet, View } from 'react-native';
import { api, type FamilyRequest } from '../../../api';
import { ApprovalBox } from '../../../components/Approval';
import { useDecide } from '../../../components/DecisionSheet';
import { RetryNote, TYPE } from '../../../components/RequestCard';
import { useToast } from '../../../components/Toast';
import { Button, Card, ErrorText, LoadState, Notice, Screen, Section, Sub, TextLink } from '../../../components/ui';
import { dateTime, josa, won } from '../../../format';
import { useLoad, useSubmit } from '../../../hooks';
import { useRequests } from '../../../requests';
import { useMe, useSession } from '../../../session';
import { useShare, WEB_URL } from '../../../share';
import { colors } from '../../../theme';
import { Text } from '../../../components/Text';

const RULE = {
  ALLOWANCE: '살림지기 한 명이 승인하면 통과돼요.',
  VISIBILITY: '살림지기 한 명이 승인하면 바로 넓어져요.',
  AGENDA: '고른 사람이 모두 승인해야 통과돼요. 한 명이라도 거절하면 끝나요.',
  CLOSURE: '살림지기가 모두 승인해야 정해져요. 한 명이라도 거절하면 끝나요.',
};
const APPROVED_FOR_KEEPER = {
  VISIBILITY: '이제 가족의 모든 지출을 함께 봐요.',
  AGENDA: '모두 같은 마음이네요.',
  CLOSURE: '취소하지 않으면 승인된 날부터 7일 뒤에 우리 집 기록을 지워요. 취소는 화면 맨 위의 경고를 눌러 할 수 있어요.',
};
const APPROVED_FOR_MEMBER = {
  ...APPROVED_FOR_KEEPER,
  VISIBILITY: '이제 모든 지출을 볼 수 있어요.',
};
/** 앱은 돈을 옮기지 않는다. 살림지기가 둘이면 서로 보낸 줄 알 수 있어서, 승인한 사람이 보낸다고 이름을 적는다. */
function approvedText(r: FamilyRequest, me: { id: number; isKeeper: boolean }) {
  if (r.type !== 'ALLOWANCE') return (me.isKeeper ? APPROVED_FOR_KEEPER : APPROVED_FOR_MEMBER)[r.type];
  const approver = r.approvers.find((a) => a.decision === 'APPROVED')!;
  if (!me.isKeeper) return `승인한 달의 내 용돈에 더해졌어요. 돈은 승인한 ${josa(approver.name, '이', '가')} 따로 보내주실 거예요.`;
  return `승인한 달의 용돈에 더해졌어요. ${approver.memberId === me.id ? '돈은 승인한 내가 쓰던 앱에서 보내주면 돼요.'
    : `돈은 승인한 ${josa(approver.name, '이', '가')} 보낼 차례예요.`}`;
}
const FORM = { ALLOWANCE: 'allowance', VISIBILITY: 'visibility', AGENDA: 'agenda', CLOSURE: 'closure' };
const STATUS = { PENDING: '기다리는 중', APPROVED: '승인됐어요', REJECTED: '거절됐어요', WITHDRAWN: '거뒀어요' };

export default function RequestScreen() {
  const id = Number(useLocalSearchParams<{ id: string }>().id);
  const router = useRouter();
  const { data: list, reload: reloadList, isMyTurn, canRetry } = useRequests();
  const loaded = useLoad(() => api.request(id));
  const decide = useDecide();
  const me = useMe();
  const locked = useSession().status === 'locked';
  const share = useShare();
  // 목록이 15초마다 새로워지므로 목록에 있으면 그쪽을 쓴다
  const r: FamilyRequest | undefined = list?.find((item) => item.id === id) ?? loaded.data;
  const reload = async () => { await Promise.all([loaded.reload(), reloadList()]); };

  const unseen = !!r?.newResult && !locked;
  useEffect(() => {
    // 실패해도 새 결과로 남아 있어 다음에 열 때 다시 남긴다
    if (unseen) void api.markResultSeen(id).then(reloadList, () => {});
  }, [unseen, id, reloadList]);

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
          <Button kind="plain" label="거절" onPress={() => decide(r, 'REJECTED')} />
          <Button label="승인" onPress={() => decide(r, 'APPROVED')} />
        </>
      ) : canRetry(r) ? (
        <Button label="고쳐서 다시 올리기" onPress={() => router.push(`/new/${FORM[r.type]}?previous=${r.id}`)} />
      ) : undefined}
    >
      {r.status === 'APPROVED' && (
        <Notice mood="yay" title="도장 꾹! 승인됐어요"
          text={approvedText(r, me)} />
      )}
      {r.status === 'REJECTED' && canRetry(r) && <Notice mood="oops" title="이번에는 거절됐어요" text="이유를 읽어보고 고쳐서 다시 올릴 수 있어요." />}

      <View style={{ gap: 10 }}>
        <ApprovalBox request={r} />
        {r.status === 'PENDING' && <Sub>{RULE[r.type]}</Sub>}
        {r.openToFamily && <Sub>가족 모두에게 보이는 일이에요.</Sub>}
        <RetryNote request={r} />
        {r.status === 'PENDING' && r.requesterId === me.id && (
          // 형제가 함께 있는 방에 보낼 수 있어서 금액과 이유는 넣지 않는다
          <Button kind="plain" icon="paper-plane-outline" label="메신저로 알리기"
            onPress={() => share(`${josa(me.name, '이', '가')} ${r.type === 'AGENDA' ? '같이 정할 일을' : `${TYPE[r.type].label} 요청을`} 올렸어요. 확인해주세요.\n${WEB_URL}/request/${r.id}`,
              '복사하지 못했어요. 가족에게 직접 알려주세요')} />
        )}
        {r.status === 'PENDING' && r.requesterId === me.id && r.approvers.every((a) => !a.decision) && <Withdraw id={r.id} />}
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
              <Sub>{a.name} · {a.decision === 'APPROVED' ? '승인' : '거절'} · {dateTime(a.decidedAt!)}</Sub>
            </Card>
          ))}
        </Section>
      )}

      {(r.previousRequestId || next) && (
        <View style={{ gap: 12 }}>
          {r.previousRequestId && <TextLink label="앞서 올린 요청 보기" onPress={() => router.push(`/request/${r.previousRequestId}`)} />}
          {next && <TextLink label="다시 올린 요청 보기" onPress={() => router.push(`/request/${next.id}`)} />}
        </View>
      )}
    </Screen>
  );
}

/** 아무도 결정하지 않았을 때만 보인다. */
function Withdraw({ id }: { id: number }) {
  const { reload } = useRequests();
  const toast = useToast();
  const [asking, setAsking] = useState(false);
  const { busy, error, submit } = useSubmit();
  const withdraw = () => submit(async () => {
    try {
      await api.withdraw(id);
      toast('요청을 거뒀어요');
    } finally {
      await reload(); // 그 사이 결정됐으면 화면이 그 결과로 바뀐다
    }
  });

  if (!asking) return <TextLink label="요청 거두기" onPress={() => setAsking(true)} />;
  return (
    <View style={{ gap: 10 }}>
      <Sub>거두면 아무도 결정할 수 없어요. 기록은 남고, 고쳐서 다시 올릴 수 있어요.</Sub>
      <ErrorText>{error}</ErrorText>
      <View style={{ flexDirection: 'row', gap: 10 }}>
        <Button kind="plain" label="그만두기" disabled={busy} onPress={() => setAsking(false)} />
        <Button kind="ink" label="거두기" busy={busy} onPress={withdraw} />
      </View>
    </View>
  );
}

const styles = StyleSheet.create({
  reason: { color: colors.ink, fontSize: 17, lineHeight: 26 },
  due: { color: colors.ink, fontSize: 15, fontWeight: '700' },
});
