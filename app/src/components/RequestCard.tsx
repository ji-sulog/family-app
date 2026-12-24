import Ionicons from '@expo/vector-icons/Ionicons';
import { useRouter } from 'expo-router';
import { useState } from 'react';
import { Pressable, StyleSheet, View } from 'react-native';
import type { FamilyRequest } from '../api';
import { ago, dateTime, won } from '../format';
import { useRequests } from '../requests';
import { colors } from '../theme';
import { type Decision, DecisionSheet } from './DecisionSheet';
import { Stamp } from './Approval';
import { Button, type IconName, Sub } from './ui';
import { Text } from './Text';

export const TYPE: Record<FamilyRequest['type'], { icon: IconName; label: string }> = {
  ALLOWANCE: { icon: 'wallet-outline', label: '용돈' },
  VISIBILITY: { icon: 'eye-outline', label: '공개 범위' },
  AGENDA: { icon: 'chatbubbles-outline', label: '의제' },
};

/** 요청 종류가 달라도 같은 카드다. 내 차례면 카드에서 바로 결정한다. */
export function RequestCard({ request: r }: { request: FamilyRequest }) {
  const router = useRouter();
  const { isMyTurn } = useRequests();
  const [deciding, setDeciding] = useState<Decision>();
  const done = r.approvers.filter((a) => a.decision).length;

  return (
    <View style={styles.card}>
      <Pressable accessibilityRole="link" accessibilityLabel={`${r.requesterName}, ${r.title}, 자세히 보기`}
        onPress={() => router.push(`/request/${r.id}`)}
        style={({ pressed }) => [styles.body, pressed && { opacity: 0.6 }]}>
        <View style={styles.icon}><Ionicons name={TYPE[r.type].icon} size={22} color={colors.ink} /></View>
        <View style={{ flex: 1, gap: 2 }}>
          <Text style={styles.meta}>{r.requesterName} · {TYPE[r.type].label} · {ago(r.createdAt)}</Text>
          <Text style={styles.title}>{r.amount != null ? won(r.amount) : r.title}</Text>
          <Text style={styles.reason} numberOfLines={2}>{r.reason}</Text>
          {r.neededBy && r.status === 'PENDING' && <Text style={styles.due}>{dateTime(r.neededBy)}까지 필요해요</Text>}
          {r.type === 'AGENDA' && r.status === 'PENDING' && <Sub>{r.approvers.length}명 중 {done}명 승인</Sub>}
        </View>
        {r.status === 'PENDING'
          ? <Text style={styles.waiting}>{isMyTurn(r) ? '내 차례' : '기다리는 중'}</Text>
          : <Stamp decision={r.status} size={46} />}
      </Pressable>
      {isMyTurn(r) && (
        <View style={styles.actions}>
          <Button kind="plain" label="반려" onPress={() => setDeciding('REJECTED')} />
          <Button label="승인" onPress={() => setDeciding('APPROVED')} />
        </View>
      )}
      {deciding && <DecisionSheet request={r} decision={deciding} onClose={() => setDeciding(undefined)} />}
    </View>
  );
}

const styles = StyleSheet.create({
  card: { backgroundColor: colors.card, borderRadius: 24, borderWidth: 1, borderColor: colors.line, padding: 16, gap: 14 },
  body: { flexDirection: 'row', gap: 12, alignItems: 'flex-start' },
  icon: { width: 44, height: 44, borderRadius: 22, backgroundColor: colors.sand, alignItems: 'center', justifyContent: 'center' },
  meta: { color: colors.sub, fontSize: 13, lineHeight: 18 },
  title: { color: colors.ink, fontSize: 19, lineHeight: 26, fontWeight: '800', letterSpacing: -0.3 },
  reason: { color: colors.ink, fontSize: 15, lineHeight: 22 },
  due: { color: colors.ink, fontSize: 14, fontWeight: '700', marginTop: 2 },
  waiting: { color: colors.ink, backgroundColor: colors.sand, fontSize: 13, fontWeight: '700', paddingHorizontal: 9, paddingVertical: 4, borderRadius: 12, overflow: 'hidden' },
  actions: { flexDirection: 'row', gap: 10 },
});
