import Ionicons from '@expo/vector-icons/Ionicons';
import { useRouter } from 'expo-router';
import { useState } from 'react';
import { Pressable, StyleSheet, View } from 'react-native';
import { api, type LetterBox, type LetterEnvelope } from '../../../api';
import { Text } from '../../../components/Text';
import { Button, Chip, Empty, LoadState, Row, Screen, Sub } from '../../../components/ui';
import { ago, josa } from '../../../format';
import { useLoad } from '../../../hooks';
import { useUnreadLetters } from '../../../letters';
import { useMe } from '../../../session';
import { colors } from '../../../theme';

/** 앞에서부터 pages쪽까지. 새 편지가 와서 자리가 밀려도 빠지는 편지가 없게 매번 처음부터 읽는다. */
async function load(box: LetterBox, pages: number) {
  let page = await api.letters(box);
  const letters = [...page.letters];
  for (let i = 1; i < pages && page.hasMore; i++) {
    page = await api.letters(box, letters[letters.length - 1].id);
    letters.push(...page.letters);
  }
  return { letters, hasMore: page.hasMore, pages };
}

function useBox(box: LetterBox, unreadCount: number) {
  const [pages, setPages] = useState(1);
  const loaded = useLoad(() => load(box, pages), { version: pages + unreadCount });
  return { ...loaded, loadingMore: loaded.data?.pages !== pages, more: () => setPages((n) => n + 1) };
}

export default function LettersScreen() {
  const router = useRouter();
  const { unread, reload: reloadUnread } = useUnreadLetters();
  const [box, setBox] = useState<LetterBox>('RECEIVED');
  const received = useBox('RECEIVED', unread?.count ?? 0);
  const sent = useBox('SENT', 0);
  const { data, error, reload, more, loadingMore } = box === 'RECEIVED' ? received : sent;

  return (
    <Screen title="편지" onRefresh={async () => { await Promise.all([reload(), reloadUnread()]); }}
      header={<View style={styles.actions}><Button icon="create-outline" label="편지 쓰기" onPress={() => router.push('/new/letter')} /></View>}>
      <Row>
        <Chip role="tab" label="받은 편지" selected={box === 'RECEIVED'} onPress={() => setBox('RECEIVED')} />
        <Chip role="tab" label="보낸 편지" selected={box === 'SENT'} onPress={() => setBox('SENT')} />
      </Row>
      <LoadState loaded={!!data} error={error} onRetry={reload} />
      {!!data?.letters.length && (
        <View style={{ gap: 10 }}>{data.letters.map((l) => <Envelope key={l.id} letter={l} box={box} />)}</View>
      )}
      {data?.hasMore && <Button kind="plain" label="지난 편지 더 보기" busy={loadingMore && !error} onPress={more} />}
      {data?.letters.length === 0 && (
        <Empty title={box === 'RECEIVED' ? '아직 받은 편지가 없어요' : '아직 보낸 편지가 없어요'}>말로 꺼내기 어려운 마음을 천천히 적어보세요.</Empty>
      )}
    </Screen>
  );
}

/** 안 읽은 편지는 닫힌 봉투, 읽은 편지는 열린 봉투다. 보낸 편지는 모두 읽어야 열린 봉투가 된다. */
function Envelope({ letter: l, box }: { letter: LetterEnvelope; box: LetterBox }) {
  const router = useRouter();
  const me = useMe();
  const received = box === 'RECEIVED';
  const others = l.recipients.filter((r) => r.memberId !== me.id);
  const read = received ? !!l.recipients.find((r) => r.memberId === me.id)?.readAt : l.recipients.every((r) => r.readAt);
  const isNew = received && !read;
  const what = l.replyToId ? '답장' : '편지';
  const title = received ? `${l.senderName}의 ${what}` : `${l.recipients.map((r) => r.name).join(', ')}에게 보낸 ${what}`;
  const detail = !received ? l.recipients.map((r) => `${josa(r.name, '은', '는')} ${r.readAt ? '읽었어요' : '아직 안 읽었어요'}`).join(', ')
    : others.length > 0 ? `${others.map((r) => r.name).join(', ')}도 함께 받았어요` : undefined;

  return (
    <Pressable accessibilityRole="link" accessibilityLabel={[title, isNew && '안 읽음', ago(l.sentAt), detail].filter(Boolean).join(', ')}
      onPress={() => router.push(`/letter/${l.id}`)} style={({ pressed }) => [styles.envelope, pressed && { opacity: 0.6 }]}>
      <View style={styles.icon}><Ionicons name={read ? 'mail-open-outline' : 'mail'} size={22} color={colors.ink} /></View>
      <View style={{ flex: 1, gap: 2 }}>
        <Text style={styles.meta}>{ago(l.sentAt)}</Text>
        <Text style={[styles.title, isNew && { fontWeight: '800' }]}>{title}</Text>
        {detail && <Sub>{detail}</Sub>}
      </View>
      {isNew && <Text style={styles.unread}>안 읽음</Text>}
    </Pressable>
  );
}

const styles = StyleSheet.create({
  actions: { flexDirection: 'row', marginTop: 14 },
  envelope: { flexDirection: 'row', alignItems: 'center', gap: 12, padding: 16, backgroundColor: colors.card, borderRadius: 24, borderWidth: 1, borderColor: colors.line },
  icon: { width: 44, height: 44, borderRadius: 22, backgroundColor: colors.sand, alignItems: 'center', justifyContent: 'center' },
  meta: { color: colors.sub, fontSize: 13, lineHeight: 18 },
  title: { color: colors.ink, fontSize: 17, lineHeight: 24 },
  unread: { color: colors.ink, backgroundColor: colors.sand, fontSize: 13, fontWeight: '700', paddingHorizontal: 9, paddingVertical: 4, borderRadius: 12, overflow: 'hidden' },
});
