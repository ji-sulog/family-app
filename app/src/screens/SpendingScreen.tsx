import { StyleSheet, Text, View } from 'react-native';
import type { Spending } from '../api';
import { addMonth, monthName, won } from '../format';
import { useLoad, useSession } from '../session';
import { Button, Card, colors, ErrorText, Row, Sub, Title } from '../ui';

export function SpendingScreen({ month, onMonth, onEdit, onVisibility }: {
  month: string;
  onMonth: (month: string) => void;
  onEdit: (spending: Spending) => void;
  onVisibility: () => void;
}) {
  const { api, me } = useSession();
  const { data, error, reload } = useLoad(() => api.spending(month));
  const isParent = me.role === 'PARENT';

  return (
    <>
      <Title>우리 집 {monthName(month)}</Title>
      {data?.visibility && (
        <Text style={styles.badge}>
          {data.visibility === 'FULL' ? '전체 공개로 보고 있어요' : '공동 지출만 보고 있어요'}
        </Text>
      )}
      <Row>
        <Button kind="plain" label="이전 달" onPress={() => onMonth(addMonth(month, -1))} />
        <Button kind="plain" label="다음 달" onPress={() => onMonth(addMonth(month, 1))} />
      </Row>
      {error && <><ErrorText>{error}</ErrorText><Button label="다시 시도" onPress={reload} /></>}
      {!data && !error && <Sub>불러오는 중이에요.</Sub>}
      {data && (
        <Card>
          {data.total !== null && <Line label="합계" amount={data.total} strong />}
          {data.expenses.map((e) => <Line key={e.category} label={e.label} amount={e.amount} />)}
          {data.allowances.map((a) => (
            <Line key={a.childId} label={isParent ? `${a.name} 용돈` : '내 용돈'} amount={a.regular + a.requested} highlight
              note={`정기 ${won(a.regular)} · 승인된 요청 ${won(a.requested)}`} />
          ))}
        </Card>
      )}
      {isParent && data && <Button label="살림 적기" onPress={() => onEdit(data)} />}
      {isParent && <Button kind="plain" label="자녀에게 보여줄 범위" onPress={onVisibility} />}
      {data?.visibility === 'SHARED_ONLY' && <Button kind="plain" label="범위 넓혀달라고 요청" onPress={onVisibility} />}
      {!isParent && <Sub>궁금한 건 부모님께 물어봐요.</Sub>}
    </>
  );
}

function Line({ label, amount, note, strong, highlight }: {
  label: string;
  amount: number | null;
  note?: string;
  strong?: boolean;
  highlight?: boolean;
}) {
  const weight = strong || highlight ? '800' : '500';
  return (
    <View style={[styles.line, highlight && styles.highlight]}>
      <View style={styles.pair}>
        <Text style={[styles.text, { fontWeight: weight }]}>{label}</Text>
        <Text style={[styles.text, { fontWeight: weight }, amount === null && { color: colors.sub }]}>
          {amount === null ? '아직 안 적었어요' : won(amount)}
        </Text>
      </View>
      {note && <Sub>{note}</Sub>}
    </View>
  );
}

const styles = StyleSheet.create({
  badge: { alignSelf: 'flex-start', backgroundColor: colors.yellow, color: colors.text, borderRadius: 12, overflow: 'hidden', paddingHorizontal: 12, paddingVertical: 5, fontSize: 14, fontWeight: '700' },
  line: { paddingVertical: 8, gap: 2 },
  highlight: { backgroundColor: colors.yellowSoft, borderRadius: 10, paddingHorizontal: 10 },
  pair: { flexDirection: 'row', justifyContent: 'space-between', gap: 12 },
  text: { color: colors.text, fontSize: 16 },
});
