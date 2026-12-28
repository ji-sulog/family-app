import Ionicons from '@expo/vector-icons/Ionicons';
import { useRouter } from 'expo-router';
import { useState } from 'react';
import { Pressable, StyleSheet, View } from 'react-native';
import { api, type LetterBox, type LetterEnvelope, type Memo } from '../../../api';
import { Text } from '../../../components/Text';
import { Button, Chip, Empty, LoadState, Row, Screen, Sub } from '../../../components/ui';
import { ago, day, josa } from '../../../format';
import { useLoad } from '../../../hooks';
import { useUnreadLetters } from '../../../letters';
import { useMe } from '../../../session';
import { colors } from '../../../theme';

/** 앞에서부터 pages쪽까지. 새 편지가 와서 자리가 밀려도 빠지는 편지가 없게 매번 처음부터 읽는다. */
async function load<T extends { id: number }>(read: Read<T>, pages: number) {
  let page = await read();
  const items = [...page.items];
  for (let i = 1; i < pages && page.hasMore; i++) {
    page = await read(items[items.length - 1].id);
    items.push(...page.items);
  }
  return { items, hasMore: page.hasMore, pages };
}

type Read<T> = (before?: number) => Promise<{ items: T[]; hasMore: boolean }>;
const readLetters = (box: LetterBox): Read<LetterEnvelope> => async (before) => {
  const { letters, hasMore } = await api.letters(box, before);
  return { items: letters, hasMore };
};
const readMemos: Read<Memo> = async (before) => {
  const { entries, hasMore } = await api.memos(before);
  return { items: entries, hasMore };
};

function useBox<T extends { id: number }>(read: Read<T>, unreadCount = 0) {
  const [pages, setPages] = useState(1);
  const loaded = useLoad(() => load(read, pages), { version: pages + unreadCount });
  return { ...loaded, loadingMore: loaded.data?.pages !== pages, more: () => setPages((n) => n + 1) };
}

export default function LettersScreen() {
  const router = useRouter();
  const { unread, reload: reloadUnread } = useUnreadLetters();
  const [box, setBox] = useState<LetterBox | 'MEMO'>('RECEIVED');
  const received = useBox(readLetters('RECEIVED'), unread?.count);
  const sent = useBox(readLetters('SENT'));
  const memos = useBox(readMemos);
  const { data, error, reload, more, loadingMore } = box === 'RECEIVED' ? received : box === 'SENT' ? sent : memos;

  return (
    <Screen title="편지" onRefresh={async () => { await Promise.all([reload(), reloadUnread()]); }}
      header={<View style={styles.actions}>{box === 'MEMO'
        ? <Button icon="create-outline" label="메모 쓰기" onPress={() => router.push('/new/memo')} />
        : <Button icon="create-outline" label="편지 쓰기" onPress={() => router.push('/new/letter')} />}</View>}>
      <Row>
        <Chip role="tab" label="받은 편지" selected={box === 'RECEIVED'} onPress={() => setBox('RECEIVED')} />
        <Chip role="tab" label="보낸 편지" selected={box === 'SENT'} onPress={() => setBox('SENT')} />
        <Chip role="tab" label="메모" selected={box === 'MEMO'} onPress={() => setBox('MEMO')} />
      </Row>
      <LoadState loaded={!!data} error={error} onRetry={reload} />
      {!!data?.items.length && (
        <View style={{ gap: 10 }}>
          {box === 'MEMO' ? memos.data?.items.map((m) => <MemoCard key={m.id} memo={m} />)
            : (box === 'RECEIVED' ? received : sent).data?.items.map((l) => <Envelope key={l.id} letter={l} box={box} />)}
        </View>
      )}
      {data?.hasMore && <Button kind="plain" label={box === 'MEMO' ? '지난 메모 더 보기' : '지난 편지 더 보기'} busy={loadingMore && !error} onPress={more} />}
      {data?.items.length === 0 && (box === 'MEMO'
        ? <Empty title="아직 적은 메모가 없어요">기억해둘 것이나 오늘 있었던 일을 적어두세요. 가족의 화면에는 보이지 않아요.</Empty>
        : <Empty title={box === 'RECEIVED' ? '아직 받은 편지가 없어요' : '아직 보낸 편지가 없어요'}>말로 꺼내기 어려운 마음을 천천히 적어보세요.</Empty>
      )}
    </Screen>
  );
}

function MemoCard({ memo }: { memo: Memo }) {
  const router = useRouter();
  return (
    <Pressable accessibilityRole="link" onPress={() => router.push(`/memo/${memo.id}`)} style={({ pressed }) => [styles.envelope, pressed && { opacity: 0.6 }]}>
      <View style={styles.icon}><Ionicons name="document-text-outline" size={22} color={colors.ink} /></View>
      <View style={{ flex: 1, gap: 2 }}>
        <Text style={styles.meta}>{ago(memo.writtenAt)}</Text>
        <Text numberOfLines={2} style={styles.title}>{memo.body}</Text>
      </View>
    </Pressable>
  );
}

/** 안 읽은 편지는 닫힌 봉투, 읽은 편지는 열린 봉투다. 보낸 편지는 모두 읽어야 열린 봉투가 된다. */
function Envelope({ letter: l, box }: { letter: LetterEnvelope; box: LetterBox }) {
  const router = useRouter();
  const me = useMe();
  const received = box === 'RECEIVED';
  const toSelf = l.senderId === me.id && l.recipients.some((r) => r.memberId === me.id);
  const waiting = new Date(l.arrivesAt) > new Date();
  const at = received ? l.arrivesAt : l.sentAt;
  const others = l.recipients.filter((r) => r.memberId !== me.id);
  const read = received ? !!l.recipients.find((r) => r.memberId === me.id)?.readAt : l.recipients.every((r) => r.readAt);
  const isNew = received && !read;
  const what = l.replyToId ? '답장' : '편지';
  const title = toSelf ? '나에게 쓴 편지' : received ? `${l.senderName}의 ${what}` : `${l.recipients.map((r) => r.name).join(', ')}에게 보낸 ${what}`;
  const detail = waiting ? `${day(new Date(l.arrivesAt))} 아침에 도착해요`
    : received && l.arrivesAt !== l.sentAt ? `${day(new Date(l.sentAt))}에 써둔 편지예요`
    : toSelf ? (received ? undefined : read ? '읽었어요' : '아직 안 읽었어요')
    : !received ? l.recipients.map((r) => `${josa(r.name, '은', '는')} ${r.readAt ? '읽었어요' : '아직 안 읽었어요'}`).join(', ')
    : others.length > 0 ? `${others.map((r) => r.name).join(', ')}도 함께 받았어요` : undefined;

  return (
    // 나에게 쓴 편지는 도착할 때까지 나도 열 수 없다
    <Pressable accessibilityRole="link" disabled={toSelf && waiting} accessibilityLabel={[title, isNew && '안 읽음', ago(at), detail].filter(Boolean).join(', ')}
      onPress={() => router.push(`/letter/${l.id}`)} style={({ pressed }) => [styles.envelope, pressed && { opacity: 0.6 }]}>
      <View style={styles.icon}><Ionicons name={waiting ? 'time-outline' : read ? 'mail-open-outline' : 'mail'} size={22} color={colors.ink} /></View>
      <View style={{ flex: 1, gap: 2 }}>
        <Text style={styles.meta}>{ago(at)}</Text>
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
