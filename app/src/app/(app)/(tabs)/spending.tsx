import { useRouter } from 'expo-router';
import { useState } from 'react';
import { StyleSheet, View } from 'react-native';
import { api, type LastChange, type Spending } from '../../../api';
import { Button, Card, IconButton, LoadState, Screen, Section, Sub, TextLink } from '../../../components/ui';
import { addMonth, changeNote, monthName, thisMonth, won } from '../../../format';
import { useLoad } from '../../../hooks';
import { useRequests } from '../../../requests';
import { useMe } from '../../../session';
import { colors } from '../../../theme';
import { Text } from '../../../components/Text';

export default function SpendingScreen() {
  const [month, setMonth] = useState(thisMonth);
  // 달마다 새로 만들어, 늦게 온 다른 달의 금액이 섞이지 않게 한다
  return <Month key={month} month={month} onMonth={setMonth} />;
}

function Month({ month, onMonth }: { month: string; onMonth: (month: string) => void }) {
  const router = useRouter();
  const { id, isKeeper } = useMe();
  const { approvedCount, waiting, family } = useRequests();
  const asked = waiting.find((r) => r.type === 'VISIBILITY');
  const siblings = isKeeper ? [] : family?.filter((m) => m.role === 'MEMBER' && m.id !== id) ?? [];
  const { data, error, reload } = useLoad(() => api.spending(month), { version: approvedCount });
  const before = useLoad(() => api.spending(addMonth(month, -1)));

  return (
    <Screen title={monthName(month)} onRefresh={async () => { await Promise.all([reload(), before.reload()]); }}
      sub={data?.visibility ? (data.visibility === 'FULL' ? '전체 공개로 보고 있어요' : '공동 지출만 보고 있어요') : undefined}
      header={(
        <View style={styles.months}>
          <IconButton icon="chevron-back" label="이전 달" style={{ marginLeft: -12 }} onPress={() => onMonth(addMonth(month, -1))} />
          <IconButton icon="chevron-forward" label="다음 달" onPress={() => onMonth(addMonth(month, 1))} />
          {month !== thisMonth() && <Button grow={false} kind="plain" label="이번 달로" onPress={() => onMonth(thisMonth())} />}
        </View>
      )}
    >
      <LoadState loaded={!!data} error={error} onRetry={reload} />
      {data && (
        <>
          {data.total !== null && <Total total={data.total} before={before.data?.total ?? null}
            without={siblings.map((m) => m.name).join(', ')} />}
          <Bars spending={data} isKeeper={isKeeper} />
          {isKeeper && <Button icon="create-outline" label={`${month === thisMonth() ? '이번 달' : monthName(month)} 합계 적기`} onPress={() => router.push(`/spending-form?month=${month}`)} />}
          {data.visibility === 'SHARED_ONLY' && (asked ? (
            <TextLink label="더 보고 싶다는 요청에 답을 기다리고 있어요" onPress={() => router.push(`/request/${asked.id}`)} />
          ) : (
            <Button icon="eye-outline" label="더 보고 싶다고 요청하기" onPress={() => router.push('/new/visibility')} />
          ))}
          {!isKeeper && <Sub>궁금한 게 있으면 살림지기에게 물어보세요.</Sub>}
        </>
      )}
    </Screen>
  );
}

/** without: 합계에서 뺀 형제의 이름. 살림지기가 보는 합계와 달라서 알려준다. */
function Total({ total, before, without }: { total: number; before: number | null; without: string }) {
  const diff = before ? total - before : null;
  return (
    <View style={{ gap: 2 }}>
      <Sub>가족 지출 합계</Sub>
      <Text style={styles.total}>{won(total)}</Text>
      {without !== '' && <Sub>{without} 용돈은 빼고 더한 금액이에요</Sub>}
      {diff !== null && total > 0 && (
        <Sub>{diff === 0 ? '지난달과 같아요' : `지난달보다 ${won(Math.abs(diff))} ${diff > 0 ? '많아요' : '적어요'}`}</Sub>
      )}
    </View>
  );
}

/** 집 전체 살림 중 내 몫이 얼마인지 같은 자로 비교해 보여준다. */
function Bars({ spending, isKeeper }: { spending: Spending; isKeeper: boolean }) {
  const written = spending.expenses.filter((e) => e.amount !== null);
  const blank = spending.expenses.filter((e) => e.amount === null);
  const allowances = spending.allowances.map((a) => ({ ...a, sum: a.regular + a.requested }));
  const max = Math.max(1, ...written.map((e) => e.amount!), ...allowances.map((a) => a.sum));
  const last = (category: string) => spending.lastChanges.find((c) => c.category === category);
  // 처음 적은 것까지 다 보여주면 길어져서, 고친 칸만 알려준다
  const edited = (change: LastChange | undefined, amount: number | null) => (change?.before ? changeNote(change, amount) : undefined);
  const share = (sum: number) => (spending.total ? Math.round((sum / spending.total) * 100) : null);

  return (
    <>
      <Section title={isKeeper ? '용돈' : '내 용돈'}>
        {allowances.map((a) => {
          const percent = share(a.sum);
          const note = edited(spending.lastChanges.find((c) => c.memberId === a.memberId), a.regular);
          return (
            <Card key={a.memberId} tone="soft">
              <Bar label={isKeeper ? a.name : '이번 달'} amount={a.sum} max={max} color={colors.yellow} strong />
              <Sub>
                정기 {won(a.regular)} · 승인된 요청 {won(a.requested)}
                {percent !== null && percent > 0 ? ` · 가족\u00a0지출의\u00a0${percent}%` : ''}
              </Sub>
              {note && <Sub>정기 용돈은 {note}</Sub>}
            </Card>
          );
        })}
        {allowances.length === 0 && <Sub>구성원을 등록하면 용돈을 여기에 모아 보여줄게요.</Sub>}
      </Section>
      <Section title={spending.visibility === 'SHARED_ONLY' ? '가족 공동 지출' : '가족 지출'}>
        <Card>
          {written.map((e) => <Bar key={e.category} label={e.label} amount={e.amount!} max={max} color={colors.bar} note={edited(last(e.category), e.amount)} />)}
          {blank.length > 0 && <Sub>아직 안 적었어요: {blank.map((e) => e.label).join(', ')}</Sub>}
          {blank.filter((e) => last(e.category)?.before).map((e) => <Sub key={e.category}>{e.label}: {edited(last(e.category), null)}</Sub>)}
        </Card>
      </Section>
    </>
  );
}

function Bar({ label, amount, max, color, strong, note }: { label: string; amount: number; max: number; color: string; strong?: boolean; note?: string }) {
  return (
    <View style={{ gap: 6 }}>
      <View style={styles.pair}>
        <Text style={[styles.text, strong && styles.strong]}>{label}</Text>
        <Text style={[styles.text, styles.strong]}>{won(amount)}</Text>
      </View>
      <View style={[styles.bar, { width: `${(amount / max) * 100}%`, backgroundColor: color }, amount === 0 && { minWidth: 0 }]} />
      {note && <Sub>{note}</Sub>}
    </View>
  );
}

const styles = StyleSheet.create({
  months: { flexDirection: 'row', alignItems: 'center', marginTop: 4, marginBottom: -8 },
  total: { color: colors.ink, fontSize: 34, lineHeight: 44, fontWeight: '800', letterSpacing: -1 },
  pair: { flexDirection: 'row', justifyContent: 'space-between', gap: 12 },
  text: { color: colors.ink, fontSize: 16, lineHeight: 22 },
  strong: { fontWeight: '800' },
  bar: { height: 12, minWidth: 6, borderRadius: 6 },
});
