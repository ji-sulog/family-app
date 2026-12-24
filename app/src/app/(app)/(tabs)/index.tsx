import { useRouter } from 'expo-router';
import { StyleSheet, Text, View } from 'react-native';
import { api } from '../../../api';
import { RequestCard } from '../../../components/RequestCard';
import { Button, Card, Empty, LoadState, Screen, Section, Sub, TextLink } from '../../../components/ui';
import { monthName, thisMonth, won } from '../../../format';
import { useLoad } from '../../../hooks';
import { useRequests } from '../../../requests';
import { useMe } from '../../../session';
import { colors } from '../../../theme';

const MAX_CARDS = 3;

export default function Home() {
  const router = useRouter();
  const me = useMe();
  const requests = useRequests();
  const month = thisMonth();
  const spending = useLoad(() => api.spending(month));
  const family = useLoad(api.members);
  const { data, mine, waiting } = requests;

  const alone = me.isParent && family.data?.length === 1;
  const notJoined = me.isParent ? family.data?.filter((m) => !m.joined) ?? [] : [];
  const recent = data?.filter((r) => r.status !== 'PENDING').slice(0, 2) ?? [];
  const title = !data ? '우리 집 살림' : mine.length > 0 ? `결정할 일이 ${mine.length}건 있어요`
    : waiting.length > 0 ? `내 요청 ${waiting.length}건을 보고 있어요` : '결정할 일이 없어요';

  return (
    <Screen title={title} sub={`${me.familyName} · ${me.name}`}
      onRefresh={async () => { await Promise.all([requests.reload(), spending.reload(), family.reload()]); }}
      header={(
        <View style={styles.actions}>
          {!me.isParent && <Button kind="ink" icon="wallet-outline" label="용돈 요청" onPress={() => router.push('/new/allowance')} />}
          <Button kind={me.isParent ? 'ink' : 'plain'} icon="chatbubbles-outline" label="의제 올리기" onPress={() => router.push('/new/agenda')} />
        </View>
      )}
    >
      <LoadState loaded={!!data} error={requests.error ?? spending.error} onRetry={() => { void requests.reload(); void spending.reload(); }} />

      {(alone || notJoined.length > 0) && (
        <Card tone="yellow">
          <Text style={styles.cardTitle}>
            {alone ? '함께할 가족을 등록해주세요' : `${notJoined.map((m) => m.name).join(', ')}님이 아직 가입하지 않았어요`}
          </Text>
          <Sub>{alone ? '이름을 등록하면 초대 코드를 만들 수 있어요.' : '초대 코드를 알려주면 바로 들어올 수 있어요.'}</Sub>
          <Button kind="ink" label={alone ? '가족 등록하기' : '초대 코드 만들기'}
            onPress={() => router.push(alone ? '/new/member' : '/family')} />
        </Card>
      )}

      {mine.length > 0 && (
        <Section title="내가 결정할 차례"
          action={mine.length > MAX_CARDS && <TextLink label={`${mine.length}건 모두 보기`} onPress={() => router.push('/requests')} />}>
          {mine.slice(0, MAX_CARDS).map((r) => <RequestCard key={r.id} request={r} />)}
        </Section>
      )}

      {spending.data && (
        <Section title={monthName(month)} action={<TextLink label="살림 보기" onPress={() => router.push('/spending')} />}>
          <Card>
            <View style={styles.figures}>
              {spending.data.total !== null && <Figure label="가족 지출" amount={spending.data.total} />}
              {!me.isParent && spending.data.allowances.map((a) => <Figure key={a.childId} label="내 용돈" amount={a.regular + a.requested} />)}
              {me.isParent && <Figure label="그중 용돈" amount={spending.data.allowances.reduce((sum, a) => sum + a.regular + a.requested, 0)} />}
            </View>
            {me.isParent && spending.data.expenses.every((e) => e.amount === null) && (
              <Button kind="plain" label="이번 달 살림 적기" onPress={() => router.push(`/spending-form?month=${month}`)} />
            )}
          </Card>
        </Section>
      )}

      {waiting.length > 0 && (
        <Section title="기다리는 내 요청">{waiting.slice(0, MAX_CARDS).map((r) => <RequestCard key={r.id} request={r} />)}</Section>
      )}

      {recent.length > 0 && (
        <Section title="최근에 끝난 일" action={<TextLink label="모두 보기" onPress={() => router.push('/requests')} />}>
          {recent.map((r) => <RequestCard key={r.id} request={r} />)}
        </Section>
      )}

      {data?.length === 0 && !alone && (
        <Empty icon="file-tray-outline" title="아직 올라온 요청이 없어요">
          {me.isParent ? '아이가 요청을 올리면 여기에 떠요. 같이 정할 일은 의제로 올려보세요.' : '필요한 게 생기면 위에서 바로 요청해보세요.'}
        </Empty>
      )}
    </Screen>
  );
}

function Figure({ label, amount }: { label: string; amount: number }) {
  return (
    <View style={{ gap: 2 }}>
      <Sub>{label}</Sub>
      <Text style={styles.amount}>{won(amount)}</Text>
    </View>
  );
}

const styles = StyleSheet.create({
  actions: { flexDirection: 'row', gap: 10, marginTop: 14 },
  cardTitle: { color: colors.ink, fontSize: 17, lineHeight: 24, fontWeight: '800' },
  figures: { flexDirection: 'row', flexWrap: 'wrap', columnGap: 32, rowGap: 12 },
  amount: { color: colors.ink, fontSize: 24, lineHeight: 32, fontWeight: '800', letterSpacing: -0.5 },
});
