import Ionicons from '@expo/vector-icons/Ionicons';
import { useRouter } from 'expo-router';
import { Pressable, StyleSheet, View } from 'react-native';
import type { FamilyRequest } from '../api';
import { ago, dateTime, josa, won } from '../format';
import { useRequests } from '../requests';
import { colors } from '../theme';
import { useDecide } from './DecisionSheet';
import { Stamp } from './Approval';
import { Button, type IconName, Sub } from './ui';
import { Text } from './Text';

export const TYPE: Record<FamilyRequest['type'], { icon: IconName; label: string }> = {
  ALLOWANCE: { icon: 'wallet-outline', label: '용돈' },
  VISIBILITY: { icon: 'eye-outline', label: '살림 보기' },
  AGENDA: { icon: 'chatbubbles-outline', label: '물어보기' },
  CLOSURE: { icon: 'exit-outline', label: '탈퇴' },
};

/** 다시 올린 요청이면 지난번에 누가 왜 반려했는지 알려준다. 지난 요청을 볼 수 없는 사람에게는 이유가 보이지 않는다. */
export function RetryNote({ request: r }: { request: FamilyRequest }) {
  const { data } = useRequests();
  if (!r.previousRequestId) return null;
  const previous = data?.find((p) => p.id === r.previousRequestId);
  const rejection = previous?.approvers.find((a) => a.decision === 'REJECTED');
  return (
    <Text style={styles.retry} numberOfLines={3}>
      <Text style={styles.strong}>다시 올린 요청</Text>
      {previous && rejection && ` · ${josa(rejection.name, '이', '가')}${previous.amount != null ? ` ${won(previous.amount)}` : ''} 거절: ${rejection.comment}`}
    </Text>
  );
}

/** 요청 종류가 달라도 같은 카드다. 내 차례면 카드에서 바로 결정한다. */
export function RequestCard({ request: r }: { request: FamilyRequest }) {
  const router = useRouter();
  const { isMyTurn } = useRequests();
  const decide = useDecide();
  const mine = isMyTurn(r);
  const what = r.amount != null ? won(r.amount) : r.title;
  const done = r.approvers.filter((a) => a.decision).length;

  return (
    <View style={styles.card}>
      <Pressable accessibilityRole="link" accessibilityLabel={[r.requesterName, TYPE[r.type].label, what, r.reason,
          r.status === 'APPROVED' ? '승인' : r.status === 'REJECTED' ? '거절' : r.status === 'WITHDRAWN' ? '거둠' : mine ? '내 차례' : '기다리는 중', ago(r.createdAt)].join(', ')}
        onPress={() => router.push(`/request/${r.id}`)}
        style={({ pressed }) => [styles.body, pressed && { opacity: 0.6 }]}>
        <View style={styles.icon}><Ionicons name={TYPE[r.type].icon} size={22} color={colors.ink} /></View>
        <View style={styles.content}>
          <View style={styles.top}>
            <Text style={[styles.meta, { flex: 1 }]}>{r.requesterName} · {TYPE[r.type].label} · {ago(r.createdAt)}</Text>
            {r.status === 'PENDING' && <Text style={styles.waiting}>{mine ? '내 차례' : '기다리는 중'}</Text>}
            {r.status === 'WITHDRAWN' && <Text style={styles.waiting}>거둠</Text>}
          </View>
          <Text style={styles.title}>{what}</Text>
          <Text style={styles.reason} numberOfLines={2}>{r.reason}</Text>
          {r.status === 'PENDING' && <RetryNote request={r} />}
          {r.neededBy && r.status === 'PENDING' && <Text style={styles.due}>{dateTime(r.neededBy)}까지 필요해요</Text>}
          {r.type === 'AGENDA' && r.status === 'PENDING' && <Sub>{r.approvers.length}명 중 {done}명 승인</Sub>}
        </View>
        {(r.status === 'APPROVED' || r.status === 'REJECTED') && <View style={styles.stamp}><Stamp decision={r.status} size={46} /></View>}
      </Pressable>
      {mine && (
        <View style={styles.actions}>
          <Button kind="plain" label="거절" onPress={() => decide(r, 'REJECTED')} />
          <Button label="승인" onPress={() => decide(r, 'APPROVED')} />
        </View>
      )}
    </View>
  );
}

const styles = StyleSheet.create({
  card: { backgroundColor: colors.card, borderRadius: 24, borderWidth: 1, borderColor: colors.line, padding: 16, gap: 14 },
  // 크게 확대한 화면에서는 금액이 숫자 중간에서 끊기지 않게 도장이 아랫줄로 내려간다
  body: { flexDirection: 'row', flexWrap: 'wrap', gap: 12, alignItems: 'flex-start' },
  content: { flex: 1, minWidth: 110, gap: 2 },
  stamp: { marginLeft: 'auto' },
  icon: { width: 44, height: 44, borderRadius: 22, backgroundColor: colors.sand, alignItems: 'center', justifyContent: 'center' },
  top: { flexDirection: 'row', alignItems: 'flex-start', gap: 8 },
  meta: { color: colors.sub, fontSize: 13, lineHeight: 18 },
  title: { color: colors.ink, fontSize: 19, lineHeight: 26, fontWeight: '800', letterSpacing: -0.3 },
  reason: { color: colors.ink, fontSize: 15, lineHeight: 22 },
  retry: { color: colors.sub, fontSize: 14, lineHeight: 21, marginTop: 2 },
  strong: { fontWeight: '700' },
  due: { color: colors.ink, fontSize: 14, fontWeight: '700', marginTop: 2 },
  waiting: { color: colors.ink, backgroundColor: colors.sand, fontSize: 13, fontWeight: '700', paddingHorizontal: 9, paddingVertical: 4, borderRadius: 12, overflow: 'hidden' },
  actions: { flexDirection: 'row', gap: 10 },
});
