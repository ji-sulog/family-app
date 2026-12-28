import { useLocalSearchParams, useRouter } from 'expo-router';
import { StyleSheet, View } from 'react-native';
import { api } from '../../../api';
import { Avatar } from '../../../components/Avatar';
import { Paper } from '../../../components/Paper';
import { Button, Card, LoadState, Screen, Sub, TextLink } from '../../../components/ui';
import { dateTime, day, josa } from '../../../format';
import { useLoad } from '../../../hooks';
import { useUnreadLetters } from '../../../letters';
import { useMe } from '../../../session';

export default function LetterScreen() {
  const id = Number(useLocalSearchParams<{ id: string }>().id);
  const router = useRouter();
  const me = useMe();
  const { reload: reloadUnread } = useUnreadLetters();
  const { data: l, error, reload } = useLoad(async () => {
    const letter = await api.openLetter(id);
    void reloadUnread();
    return letter;
  });

  if (!l) return <Screen title="편지" back="/letters"><LoadState loaded={false} error={error} onRetry={reload} /></Screen>;
  const mine = l.senderId === me.id;
  const toSelf = mine && l.recipients.some((r) => r.memberId === me.id);
  const reserved = l.arrivesAt !== l.sentAt;
  const waiting = new Date(l.arrivesAt) > new Date();
  const what = l.replyToId ? '답장' : '편지';
  const others = l.recipients.filter((r) => r.memberId !== me.id).map((r) => r.name).join(', ');

  return (
    <Screen title={toSelf ? '나에게 쓴 편지' : mine ? `${others}에게 보낸 ${what}` : `${l.senderName}의 ${what}`} sub={dateTime(mine && !toSelf ? l.sentAt : l.arrivesAt)} back="/letters" onRefresh={reload}
      footer={!mine && <Button icon="create-outline" label="답장 쓰기" onPress={() => router.push(`/new/letter?reply=${l.id}`)} />}>
      <LoadState loaded error={error} onRetry={reload} />
      <Paper>{l.body}</Paper>
      {reserved && (waiting ? <Sub>{day(new Date(l.arrivesAt))} 아침 8시에 도착해요.</Sub> : <Sub>{dateTime(l.sentAt)}에 써둔 편지예요.</Sub>)}
      {toSelf || waiting ? null : mine ? (
        <Card>
          {l.recipients.map((r) => (
            <View key={r.memberId} style={styles.person}>
              <Avatar id={r.memberId} name={r.name} joined size={36} />
              <View style={{ flex: 1 }}>
                <Sub>{josa(r.name, '은', '는')} {r.readAt ? `${dateTime(r.readAt)}에 읽었어요` : '아직 안 읽었어요'}</Sub>
              </View>
            </View>
          ))}
        </Card>
      ) : !!others && <Sub>{others}도 함께 받았어요.</Sub>}
      {l.replyToId && <TextLink label="어떤 편지의 답장인지 보기" onPress={() => router.push(`/letter/${l.replyToId}`)} />}
    </Screen>
  );
}

const styles = StyleSheet.create({
  person: { flexDirection: 'row', alignItems: 'center', gap: 10 },
});
