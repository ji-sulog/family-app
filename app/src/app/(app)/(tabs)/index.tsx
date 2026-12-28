import { useRouter } from 'expo-router';
import { StyleSheet, View } from 'react-native';
import { api } from '../../../api';
import { BulletinCard } from '../../../components/BulletinCard';
import { FamilyRow } from '../../../components/FamilyRow';
import { PhotoThumb } from '../../../components/PhotoImage';
import { RequestCard } from '../../../components/RequestCard';
import { Button, Card, Empty, LoadState, Notice, Screen, Section, Sub, TextLink } from '../../../components/ui';
import { josa, monthName, thisMonth, won } from '../../../format';
import { useLoad } from '../../../hooks';
import { useUnreadLetters } from '../../../letters';
import { PushOffer } from '../../../push';
import { useRequests } from '../../../requests';
import { useMe } from '../../../session';
import { colors } from '../../../theme';
import { Text } from '../../../components/Text';

const MAX_CARDS = 3;
const DAY_MS = 24 * 60 * 60 * 1000;

export default function Home() {
  const router = useRouter();
  const me = useMe();
  const requests = useRequests();
  const month = thisMonth();
  const spending = useLoad(() => api.spending(month), { version: requests.approvedCount });
  const { data, family, mine, results, waiting } = requests;
  const { unread, reload: reloadUnread } = useUnreadLetters();
  const photos = useLoad(() => api.photos());
  const bulletins = useLoad(api.bulletinsNow);

  const alone = me.isKeeper && family?.length === 1;
  const notJoined = me.isKeeper ? family?.filter((m) => !m.joined) ?? [] : [];
  // 내가 들어온 뒤, 최근 하루 안에 들어온 가족. 들어온 때는 살림지기에게만 온다.
  const since = Math.max(Date.now() - DAY_MS, Date.parse(family?.find((m) => m.id === me.id)?.joinedAt ?? '') || 0);
  const arrived = family?.filter((m) => m.joinedAt && Date.parse(m.joinedAt) > since) ?? [];
  const recent = data?.filter((r) => r.status !== 'PENDING' && !r.newResult).slice(0, 2) ?? [];
  const turns = new Set(data?.filter((r) => r.status === 'PENDING').flatMap((r) => r.approvers.filter((a) => !a.decision).map((a) => a.memberId)));
  const title = !data ? '우리 집 살림' : mine.length > 0 ? `도장 기다리는 일이\n${mine.length}건 있어요`
    : results.length > 0 ? `새로 나온 결과가\n${results.length}건 있어요` : waiting.length > 0 ? `도장을 기다리는\n내 요청이 ${waiting.length}건 있어요` : '오늘은 정할 일이 없어요';

  // 붙어 있는 공지가 있으면 결정할 일 바로 아래에, 없으면 쓰는 버튼만 아래쪽에 둔다
  const board = bulletins.data && (
    <Section title="가족 공지" action={<TextLink label="공지 모두 보기" onPress={() => router.push('/bulletins')} />}>
      {bulletins.data.slice(0, MAX_CARDS).map((b) => <BulletinCard key={b.id} bulletin={b} onChange={bulletins.reload} />)}
      <Button kind="plain" icon="megaphone-outline" label="공지 쓰기" onPress={() => router.push('/new/bulletin')} />
    </Section>
  );

  return (
    <Screen title={title} sub={`${me.familyName} · ${me.name}`}
      onRefresh={async () => { await Promise.all([requests.reload(), spending.reload(), reloadUnread(), photos.reload(), bulletins.reload()]); }}
      top={family && <FamilyRow members={family} turns={turns} />}
      header={(
        <View style={styles.actions}>
          {!me.isKeeper && <Button icon="wallet-outline" label="용돈 요청" onPress={() => router.push('/new/allowance')} />}
          <Button kind="plain" icon="chatbubbles-outline" label="가족에게 물어보기" onPress={() => router.push('/new/agenda')} />
        </View>
      )}
    >
      <LoadState loaded={!!data} error={requests.error ?? spending.error} onRetry={() => { void requests.reload(); void spending.reload(); }} />

      {(alone || notJoined.length > 0) && (
        <Notice mood="hello" title={alone ? '아직 혼자예요. 가족을 불러볼까요?' : `${notJoined.map((m) => m.name).join(', ')} 자리가 비어 있어요`}
          text={alone ? '이름을 등록하면 초대 링크를 보낼 수 있어요.' : '초대 링크를 보내면 바로 들어올 수 있어요.'}>
          <Button kind={alone ? 'primary' : 'plain'} label={alone ? '가족 등록하기' : '초대 링크 보내기'}
            onPress={() => router.push(alone ? '/new/member' : '/family')} />
        </Notice>
      )}

      <PushOffer />

      {mine.length > 0 && (
        <Section title="내가 결정할 차례"
          action={mine.length > MAX_CARDS && <TextLink label={`${mine.length}건 모두 보기`} onPress={() => router.push('/requests')} />}>
          {mine.slice(0, MAX_CARDS).map((r) => <RequestCard key={r.id} request={r} />)}
        </Section>
      )}

      {results.length > 0 && (
        <Section title="새로 나온 결과"
          action={results.length > MAX_CARDS && <TextLink label={`${results.length}건 모두 보기`} onPress={() => router.push('/requests')} />}>
          {results.slice(0, MAX_CARDS).map((r) => <RequestCard key={r.id} request={r} />)}
        </Section>
      )}

      {!!bulletins.data?.length && board}

      {!!unread?.count && (
        <Notice mood="hello" title={unread.senders.includes(me.name) ? '편지가 도착했어요' : `${josa(unread.senders.join(', '), '이', '가')} 편지를 보냈어요`} text={`안 읽은 편지가 ${unread.count}통 있어요.`}>
          <Button kind="plain" icon="mail-outline" label="편지 보러 가기" onPress={() => router.push('/letters')} />
        </Notice>
      )}

      {arrived.length > 0 && (
        <Notice mood="yay" title={`${josa(arrived.map((m) => m.name).join(', '), '이', '가')} 들어왔어요`}
          text="모르는 일이면 가족 탭에서 새 링크를 만들어주세요. 들어온 기기가 바로 로그아웃돼요." />
      )}

      {spending.data && (
        <Section title={monthName(month)} action={<TextLink label="살림 보기" onPress={() => router.push('/spending')} />}>
          <Card>
            <View style={styles.figures}>
              {spending.data.total !== null && <Figure label="가족 지출" amount={spending.data.total} />}
              {!me.isKeeper && spending.data.allowances.map((a) => <Figure key={a.memberId} label="내 용돈" amount={a.regular + a.requested} />)}
              {me.isKeeper && <Figure label="그중 용돈" amount={spending.data.allowances.reduce((sum, a) => sum + a.regular + a.requested, 0)} />}
            </View>
            {me.isKeeper && spending.data.expenses.every((e) => e.amount === null) && (
              <Button kind="plain" label="이번 달 살림 적기" onPress={() => router.push(`/spending-form?month=${month}`)} />
            )}
          </Card>
        </Section>
      )}

      {waiting.length > 0 && (
        <Section title="기다리는 내 요청">{waiting.slice(0, MAX_CARDS).map((r) => <RequestCard key={r.id} request={r} />)}</Section>
      )}

      {recent.length > 0 && (
        <Section title="최근에 끝난 일" action={<TextLink label="요청 모두 보기" onPress={() => router.push('/requests')} />}>
          {recent.map((r) => <RequestCard key={r.id} request={r} />)}
        </Section>
      )}

      {data?.length === 0 && !alone && (
        <Empty title="조용한 하루네요">
          {me.isKeeper ? '요청이 올라오면 여기에 보여줄게요. 같이 정하고 싶은 일은 가족에게 물어보세요.' : '필요한 게 생기면 언제든 편하게 올려보세요.'}
        </Empty>
      )}

      {bulletins.data?.length === 0 && board}

      {photos.data && (
        <Section title="우리 집 사진" action={photos.data.photos.length > 0 && <TextLink label="사진 모두 보기" onPress={() => router.push('/photos')} />}>
          {photos.data.photos.length > 0 && (
            <View style={styles.photos}>
              {photos.data.photos.slice(0, MAX_CARDS).map((p) => <PhotoThumb key={p.id} photo={p} style={styles.photo} />)}
            </View>
          )}
          <Button kind="plain" icon="image-outline" label="사진 올리기" onPress={() => router.push('/new/photo')} />
        </Section>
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
  figures: { flexDirection: 'row', flexWrap: 'wrap', columnGap: 32, rowGap: 12 },
  photos: { flexDirection: 'row', gap: 8 },
  photo: { width: '31.5%' },
  amount: { color: colors.ink, fontSize: 24, lineHeight: 32, fontWeight: '800', letterSpacing: -0.5 },
});
